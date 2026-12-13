package com.jmnext.data

import android.content.Context
import com.jmnext.BuildConfig
import com.jmnext.JmApp
import com.jmnext.ui.Notices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 启动时检查一次更新（很久以前提过、2.2.2 补上）。
 *
 * 规则：
 * - 一进应用就跑一次，但**每天最多一次**（结果时间记在独立 prefs 里）；
 * - 只在**真的有新版本**时提示；已最新 / 网络不通 / GitHub 挂了都静默；
 * - 同一版本只提示一次，避免每天开机都弹同一条；
 * - 只发一个 GET（`releases/latest`），不带任何本机信息；
 * - 用顶部提示条（[Notices]），不弹窗、不打断。
 */
object StartupUpdateCheck {

    private const val PREFS = "jm_update_check"
    private const val KEY_LAST_AT = "last_check_at"
    private const val KEY_LAST_TAG = "last_notified_tag"
    private const val MIN_INTERVAL_MS = 24L * 60 * 60 * 1000

    fun shouldCheck(context: Context, now: Long = System.currentTimeMillis(), force: Boolean = false): Boolean {
        if (force) return true
        val sp = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return now - sp.getLong(KEY_LAST_AT, 0L) >= MIN_INTERVAL_MS
    }

    /** 执行检查（协程内调用）。有新版本返回 tag，否则 null。 */
    suspend fun run(app: JmApp, force: Boolean = false): String? = withContext(Dispatchers.IO) {
        if (!shouldCheck(app, force = force)) return@withContext null
        val sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        // 跟随用户在「关于 → 更新源」里的选择；没选过就是自动
        val sourceId = runCatching {
            com.jmnext.data.prefs.AppPrefs(
                com.jmnext.data.prefs.SharedPrefsKeyValueStore(app, "jm_prefs"),
            ).updateSource
        }.getOrDefault(com.jmnext.data.UpdateSources.AUTO)
        // nightly 包只跟 nightly 通道比，否则会被提示"升级"到正式版（两者不是一条版本线）
        val nightly = UpdateCheck.isNightlyBuild(BuildConfig.APPLICATION_ID)
        val tag = if (nightly) {
            UpdateFetcher.nightly(app.repository.okHttp, sourceId)?.tag
        } else {
            UpdateFetcher.latest(app.repository.okHttp, sourceId)?.tag
        }
        // 成功失败都记时间：失败时也不该频繁重试，避免离线用户被反复打网络
        sp.edit().putLong(KEY_LAST_AT, System.currentTimeMillis()).apply()
        if (tag == null) return@withContext null
        val newer = if (nightly) {
            UpdateCheck.isNightlyNewer(tag, BuildConfig.VERSION_NAME)
        } else {
            UpdateCheck.isNewer(tag, BuildConfig.VERSION_NAME)
        }
        if (!newer) return@withContext null
        if (sp.getString(KEY_LAST_TAG, null) == tag) return@withContext null
        sp.edit().putString(KEY_LAST_TAG, tag).apply()

        withContext(Dispatchers.Main) {
            Notices.show("有新版本 $tag（当前 ${BuildConfig.VERSION_NAME}），可在「我的 → 关于」查看")
        }
        tag
    }
}
