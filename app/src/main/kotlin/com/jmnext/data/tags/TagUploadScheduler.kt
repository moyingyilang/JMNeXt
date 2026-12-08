package com.jmnext.data.tags

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.jmnext.JmApp
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * 标签贡献包的上传调度（2.5.0）。
 *
 * 三种模式：
 *  · manual    —— 只在用户点「上传」时提交
 *  · immediate —— 采集到新数据后尽快提交，但同一设备 30 分钟内最多一次
 *  · daily     —— 每天本地时间 00:00 左右提交一次
 *
 * 为什么用 WorkManager 而不是自己起定时器：系统会做批量与休眠唤醒，
 * 不需要常驻进程，也不需要精确闹钟权限。
 */
object TagUploadScheduler {
    private const val UNIQUE_DAILY = "tag-upload-daily"
    private const val UNIQUE_NOW = "tag-upload-now"
    private const val MIN_INTERVAL_MS = 30 * 60 * 1000L

    /** 根据设置同步每日任务：开启/关闭都调用一次即可。 */
    fun syncDaily(context: Context) {
        val app = context.applicationContext as JmApp
        val prefs = app.appPrefs
        val wm = WorkManager.getInstance(context)
        val enabled = prefs.tagHarvest && prefs.tagUploadMode == "daily"
        if (!enabled) {
            wm.cancelUniqueWork(UNIQUE_DAILY)
            return
        }
        val request = PeriodicWorkRequestBuilder<TagUploadWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(millisUntilNextMidnight(), TimeUnit.MILLISECONDS)
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(),
            )
            .build()
        wm.enqueueUniquePeriodicWork(UNIQUE_DAILY, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    /** 立即模式：节流后入队一次。 */
    fun maybeImmediate(context: Context) {
        val app = context.applicationContext as JmApp
        val prefs = app.appPrefs
        if (!prefs.tagHarvest || prefs.tagUploadMode != "immediate") return
        if (System.currentTimeMillis() - prefs.tagLastUploadAt < MIN_INTERVAL_MS) return
        val request = OneTimeWorkRequestBuilder<TagUploadWorker>()
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(),
            )
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(UNIQUE_NOW, ExistingWorkPolicy.KEEP, request)
    }

    private fun millisUntilNextMidnight(): Long {
        val now = Calendar.getInstance()
        val next = (now.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return (next.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)
    }
}

class TagUploadWorker(appContext: Context, params: WorkerParameters) :
    Worker(appContext, params) {

    override fun doWork(): Result {
        val app = applicationContext as JmApp
        val prefs = app.appPrefs
        if (!prefs.tagHarvest) return Result.success()
        val result = runCatching {
            kotlinx.coroutines.runBlocking {
                app.tagHarvest.upload(prefs.tagUploadUrl, prefs.tagDeviceCode)
            }
        }.getOrThrow()
        return result.fold(
            onSuccess = {
                prefs.tagLastUploadAt = System.currentTimeMillis()
                Result.success()
            },
            onFailure = {
                if (runAttemptCount < 2) Result.retry() else Result.failure()
            },
        )
    }
}
