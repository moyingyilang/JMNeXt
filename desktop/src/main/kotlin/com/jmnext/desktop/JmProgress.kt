package com.jmnext.desktop

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.progressindicator.CircularProgressIndicator as NexioCircularProgressIndicator
import com.haooz.nexioui.progressindicator.ProgressIndicatorDefaults

/** 桌面端圆形进度指示器：2.7.0 起走 NexioUI，默认隐藏轨道底圈。 */
@Composable
fun JmProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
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
