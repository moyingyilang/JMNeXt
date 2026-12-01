package com.jmnext.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.StringRes
import com.jmnext.R

/**
 * 桌面图标可选（2.3.3）。
 *
 * 做法：每个配色一个 `activity-alias`（见 AndroidManifest），运行时只启用用户选中的那个，
 * 其余 disable —— 这样启动器里始终只有一个入口，图标跟着选中项走。
 *
 * 为什么不用别名切换 + 重启进程：`setComponentEnabledSetting(..., DONT_KILL_APP)` 已经够用，
 * 杀掉进程反而会让用户觉得"换图标把应用闪退了"。部分启动器（尤其第三方桌面）不会立刻刷新，
 * 这是启动器的缓存问题，改不了，只能在设置项说明里写清楚。
 */
enum class AppIcon(
    val id: String,
    @param:StringRes val labelRes: Int,
    val aliasName: String,
) {
    OrangeDark("od", R.string.app_icon_od, "com.jmnext.MainActivityOD"),
    OrangeLight("ol", R.string.app_icon_ol, "com.jmnext.MainActivityOL"),
    CyanDark("cd", R.string.app_icon_cd, "com.jmnext.MainActivityCD"),
    CyanLight("cl", R.string.app_icon_cl, "com.jmnext.MainActivityCL"),
}

object AppIcons {

    fun byId(id: String?): AppIcon = AppIcon.entries.firstOrNull { it.id == id } ?: AppIcon.OrangeDark

    /**
     * 让 [id] 对应的别名成为唯一启用的入口。
     *
     * 逐个设置而不是只开一个：manifest 里的 `android:enabled` 只是初始值，
     * 之后的状态由系统持久化，所以必须显式把其它的关掉，否则会出现多个图标。
     */
    fun apply(context: Context, id: String?) {
        val target = byId(id)
        val pm = context.packageManager
        for (icon in AppIcon.entries) {
            val component = ComponentName(context.packageName, icon.aliasName)
            val state = if (icon == target) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            runCatching {
                pm.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
            }
        }
    }
}
