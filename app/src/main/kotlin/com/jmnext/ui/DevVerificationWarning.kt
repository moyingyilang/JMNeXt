package com.jmnext.ui

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import com.jmnext.BuildConfig
import com.jmnext.R

/**
 * 2026/2027 起 Google 要求所有在认证 Android 设备上运行的 App 由开发者向 Google 提交实名。
 *
 * 我们不做这件事，所以在**每个新版本**第一次启动时说明一次，并把选择记下来。
 *
 * 为什么自己写而不依赖 FreeDroidWarn：
 *  - 那个库只有 Java（AAR），还会拖进 appcompat，和本项目「纯 Kotlin」的取向不符；
 *  - 它的 API 只接受 Application context 时容易踩 BadTokenException，这里直接用 Activity；
 *  - 提示文案需要按我们的语气写，而不是引用别家的措辞。
 *
 * 用框架自带的 android.app.AlertDialog，不引入 material/appcompat 依赖。
 */
object DevVerificationWarning {
    private const val PREFS = "jm_prefs"
    private const val KEY_LAST_WARNED = "dev_verify_warned_version_code"
    private const val URL_INFO = "https://keepandroidopen.org"
    private const val URL_SOLUTIONS = "https://keepandroidopen.org"

    /** 版本号变了才弹一次；同版本反复冷启动不会骚扰。 */
    fun showIfNewVersion(activity: ComponentActivity) {
        val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val warned = prefs.getInt(KEY_LAST_WARNED, 0)
        if (BuildConfig.VERSION_CODE <= warned) return
        prefs.edit().putInt(KEY_LAST_WARNED, BuildConfig.VERSION_CODE).apply()

        runCatching {
            AlertDialog.Builder(activity)
                .setMessage(R.string.dev_verify_message)
                .setPositiveButton(R.string.dev_verify_ok, null)
                .setNeutralButton(R.string.dev_verify_local_install) { _, _ -> open(activity, URL_SOLUTIONS) }
                .setNegativeButton(R.string.dev_verify_more) { _, _ -> open(activity, URL_INFO) }
                .show()
        }
    }

    private fun open(activity: ComponentActivity, url: String) {
        runCatching {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }
}
