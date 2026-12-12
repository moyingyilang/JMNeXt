package com.jmnext.ui

import android.content.Context

/**
 * 2026/2027 起 Google 要求所有在认证 Android 设备上运行的 App 由开发者向 Google 提交实名。
 *
 * 我们不做这件事，所以在**每个新版本**第一次启动时说明一次，并把选择记下来。
 *
 * 这里只负责「该不该弹」的持久化判断；弹窗本体是 Compose 的
 * [DevVerificationWarningDialog]，跟随 JmTheme 的配色与圆角，不引入任何平台 AlertDialog。
 */
object DevVerificationWarning {
    private const val PREFS = "jm_prefs"
    private const val KEY_LAST_WARNED = "dev_verify_warned_version_code"

    /** 版本号变了才需要提示；同版本反复冷启动不骚扰。 */
    fun shouldShow(context: Context, versionCode: Int): Boolean {
        val warned = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_LAST_WARNED, 0)
        return versionCode > warned
    }

    /** 用户已经看过并点了按钮：记下版本号，这个版本不再弹。 */
    fun markShown(context: Context, versionCode: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_LAST_WARNED, versionCode)
            .apply()
    }
}
