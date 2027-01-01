package com.jmnext.ui.components

import androidx.compose.runtime.Composable
import com.haooz.nexioui.switch.SwitchColors
import com.haooz.nexioui.switch.SwitchDefaults
import com.jmnext.ui.theme.JmTheme

/**
 * 开关颜色。
 *
 * NexioUI 默认的浅色关态轨道是 #E5E5E5，放在白卡上几乎隐形（对比度约 1.2）；
 * 这里用当前主题的强描边色替掉关态轨道，保持浅/深主题都可辨认。
 */
@Composable
fun jmSwitchColors(): SwitchColors {
    val c = JmTheme.colors
    val base = SwitchDefaults.colors()
    val offTrack = c.strokeStrong
    return base.copy(
        uncheckedTrackColor = offTrack,
        disabledUncheckedTrackColor = offTrack.copy(alpha = 0.5f),
    )
}
