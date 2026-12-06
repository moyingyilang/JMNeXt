package com.jmnext.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import com.jmnext.ui.theme.JmSpring

/**
 * 统一的行级按压反馈（2.4.0）。
 *
 * 之前只有 `GlassSurface`（卡片）和 ComicRow 的分组行有缩放反馈；
 * 设置行、详情动作行、筛选胶囊这些"自己写 clickable"的地方按下去是没反应的。
 * 用同一个修饰符把临界阻尼缩放补上，保证"能点的东西按下去都有回应"。
 */
fun Modifier.jmPressScale(
    interaction: MutableInteractionSource,
    pressedScale: Float = 0.985f,
): Modifier = composed {
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = JmSpring.press,
        label = "jmPressScale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** 便捷重载：内部自建 interactionSource（不适合需要外部共享 interaction 的场景）。 */
@Composable
fun rememberPressInteraction(): MutableInteractionSource =
    androidx.compose.runtime.remember { MutableInteractionSource() }
