package com.jmnext.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.progressindicator.CircularProgressIndicator as NexioCircularProgressIndicator
import com.haooz.nexioui.progressindicator.ProgressIndicatorDefaults
import com.jmnext.ui.theme.JmTheme

/**
 * 圆形进度指示器。
 *
 * 2.7.0 起走 NexioUI 版本；默认隐藏轨道底圈，保持与原 Material 进度环相近的观感。
 */
@Composable
fun JmProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = JmTheme.colors.accent,
    strokeWidth: Dp = 2.5.dp,
    size: Dp = 24.dp,
) {
    NexioCircularProgressIndicator(
        modifier = modifier,
        colors = ProgressIndicatorDefaults.progressIndicatorColors(
            foregroundColor = color,
            backgroundColor = Color.Transparent,
        ),
        strokeWidth = strokeWidth,
        size = size,
    )
}
