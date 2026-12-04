package com.jmnext.desktop

import com.jmnext.data.UpdateCheck
import com.jmnext.data.UpdateSources

/**
 * 桌面端启动时检查更新（2.3.3.1）：与 Android 的 `StartupUpdateCheck` 同一套规则。
 *
 * - 每天最多一次，结果时间落在 `jm_update_check`
 * - 只有真的有新版本才提示；最新/失败都静默
 * - 同一版本只提示一次
 * - 跟随「关于 → 更新源」的选择
 *
 * 这就是"桌面端每个更新都跟随 Android"的具体体现：Android 有的登录、收藏、检查更新，
 * 桌面端必须有一份等价实现，而不是等下次顺手。
 */
object StartupUpdateCheck {

    private val prefs = PreferencesKeyValueStore("jm_update_check")
    private val appearance = PreferencesKeyValueStore("jm_appearance")
    private const val KEY_LAST_AT = "last_check_at"
    private const val KEY_LAST_TAG = "last_notified_tag"
    private const val MIN_INTERVAL_MS = 24L * 60 * 60 * 1000

    /** 有新版本时返回 tag，否则 null。调用方负责用 [Notices] 提示。 */
    suspend fun run(okHttp: okhttp3.OkHttpClient): String? {
        val now = System.currentTimeMillis()
        val last = prefs.getString(KEY_LAST_AT, null)?.toLongOrNull() ?: 0L
        if (now - last < MIN_INTERVAL_MS) return null

        val source = appearance.getString("updateSource", null) ?: UpdateSources.AUTO
        val tag = runCatching { UpdateCheck.fetchLatestTag(okHttp, source) }.getOrNull()
        prefs.putString(KEY_LAST_AT, now.toString())
        if (tag == null) return null
        if (!UpdateCheck.isNewer(tag, DESKTOP_VERSION)) return null
        if (prefs.getString(KEY_LAST_TAG, null) == tag) return null
        prefs.putString(KEY_LAST_TAG, tag)
        return tag
    }
}
