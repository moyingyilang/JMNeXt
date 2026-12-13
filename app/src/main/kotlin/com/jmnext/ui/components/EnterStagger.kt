package com.jmnext.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.jmnext.LiteFeatures
import com.jmnext.ui.theme.rememberJmMotion
import kotlin.math.min

/** 参与逐项入场的最大条目数（约一屏）。 */
private const val STAGGER_MAX_ITEMS = 8

/**
 * 列表条目的**首次入场**：淡入 + 轻微上浮，并按序号错开。
 *
 * 为什么不用现成的 `animateItem()`：它管的是"条目在列表里移动/新增/移除"的位移动画，
 * 首屏一次性刷出十几张卡时，所有卡是**同时**淡入的 —— 一片整齐的同时出现，反而显得生硬，
 * 也读不出"这些是刚加载出来的"。
 *
 * 这里做两件事：
 * 1. 用 [com.jmnext.ui.theme.JmMotionTable.listEnter] 的时长与曲线（与其它运动同一套节奏）；
 * 2. 按序号延迟，但**封顶 8 项**（`min(index, 7) * 30ms`）：再往后的条目早就滚出屏幕了，
 *    给它们也排队只会让"划到第 30 项"时那一条比别的慢半拍地冒出来。
 *
 * 只在**首次组合**播一次：状态存在条目自己的 `remember` 里，滚动回来的条目不会重复演。
 * lite 包（[LiteFeatures.itemAnimations] = false）与"减少动画"下直接返回原 Modifier ——
 * 后者靠 listEnter 退化到 120ms 且无位移判定（与 [com.jmnext.ui.rememberJmPressScale] 同一约定）。
 */
@Composable
fun Modifier.jmEnterStagger(index: Int): Modifier {
    if (!LiteFeatures.itemAnimations) return this
    // 只给首屏那一屏幕的条目播入场。懒列表滚出屏幕后条目会被回收，
    // 再滚回来是**重新组合**，`remember` 里的状态也跟着没了 ——
    // 不加这个门槛，往回翻的时候每一屏都会再淡入一次，像是页面在闪。
    if (index >= STAGGER_MAX_ITEMS) return this
    val motion = rememberJmMotion()
    val spec = motion.listEnter
    // 减少动画时 token 会退化成 120ms 的淡入：此时只做透明度，不做位移
    val reduceMotion = spec.durationMillis == 120
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val progress by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        // 时长/曲线仍取 token（不同风格快慢不同），只额外加一个按序号的延迟
        animationSpec = tween(
            durationMillis = spec.durationMillis,
            delayMillis = min(index, STAGGER_MAX_ITEMS - 1) * 30,
            easing = spec.easing,
        ),
        label = "jmEnterStagger",
    )
    return this.graphicsLayer {
        alpha = progress
        if (!reduceMotion) translationY = (1f - progress) * 12.dp.toPx()
    }
}
