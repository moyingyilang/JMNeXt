package com.jmnext.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/**
 * 越界回弹（橡皮筋）。
 *
 * 为什么自己做：`Modifier.overscroll(rememberOverscrollEffect())` 给的是**系统默认**效果
 * （Android 12+ 是平台拉伸、更早是边缘发光），幅度与手感都不受控，也没有“松手弹回”的过冲。
 * 这里用 `nestedScroll` 自己接管「滚动已经到头、但手指还在推」的那部分位移：
 *
 * - 位移量按 `sqrt` 阻尼（越推越沉，不会无限跟手）；
 * - 最大位移受 [maxOffsetPx] 限制；
 * - 松手后用 spring 弹回 0，带轻微过冲 —— 这就是“灵动”的来源。
 *
 * 接入方式：在整个导航内容外面套一层 `Modifier.rubberBand(state)` 即可，
 * 内部列表本身的滚动不受影响（只在它们消费不掉的多余位移上生效）。
 */
@Stable
class RubberBandState internal constructor() {
    /** 当前视觉位移（px，正=向下拉、负=向上推）。 */
    var offset by mutableFloatStateOf(0f)
        internal set

    internal var maxOffsetPx = 180f
    /** 累计"未加阻力的拉伸量"（px）。阻力曲线作用在它上面，而不是直接叠加位移。 */
    internal var raw = 0f
}

@Composable
fun rememberRubberBandState(): RubberBandState {
    val density = LocalDensity.current
    return remember {
        RubberBandState().also { it.maxOffsetPx = with(density) { 120.dp.toPx() } }
    }
}

/**
 * 把橡皮筋接进内容。
 *
 * 注意：**只接管“没人消费”的位移**（`postScroll` 的 leftover），所以列表正常滚动、
 * 到边界后继续推才会出现回弹。
 */
@Composable
fun Modifier.rubberBand(state: RubberBandState): Modifier {
    // lite：越界回弹整段不装（nestedScroll + graphicsLayer 都是每帧成本）
    if (com.jmnext.LiteFeatures.ENABLED) return this
    val scope = rememberCoroutineScope()
    val anim = remember { Animatable(0f) }

    // Animatable 的值回写到 state，供 graphicsLayer 读取
    val connection = remember(state) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                val dy = available.y
                if (dy == 0f) return Offset.Zero
                // 方向变了（拉到一半改反推）：累计量清零重新计，避免"先拉后推"越推越紧
                if (state.raw != 0f && sign(state.raw) != sign(dy)) state.raw = 0f
                state.raw += dy
                // **指数阻力**（HyperOS/Android 12 拉伸的手感）：
                // 位移 = 上限 × (1 - e^(-raw/上限))。前半程跟手，后半程迅速变硬，
                // 永远不会超过上限 —— 比 sqrt 更"拉不动"，而不是均匀地拖到 120dp。
                val limit = state.maxOffsetPx
                val soft = limit * (1f - kotlin.math.exp(-abs(state.raw) * 0.9f / limit))
                state.offset = sign(state.raw) * soft
                return Offset(0f, dy)
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (state.offset != 0f) {
                    anim.snapTo(state.offset)
                    // **速度继承**：甩出去的那一下带进回弹，而不是从 0 速开始弹
                    val v = (available.y * 0.35f).coerceIn(-4000f, 4000f)
                    anim.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = 0.85f,
                            stiffness = Spring.StiffnessMedium,
                        ),
                        initialVelocity = v,
                    ) { state.offset = value }
                }
                state.raw = 0f
                return Velocity.Zero
            }
        }
    }

    return this
        .nestedScroll(connection)
        .graphicsLayer {
            val limit = state.maxOffsetPx
            val pull = (abs(state.offset) / limit).coerceIn(0f, 1f)
            // 平移只走 88%：留一点给"拉伸"，否则看起来只是整块被挪位。
            translationY = state.offset * 0.88f
            // 纵向被拉长、横向微微收一下 —— Android 12 拉伸效果的近似：
            // 边界处像一张被拽住一角的纸，而不是一块整体位移的板。
            scaleY = 1f + pull * 0.02f
            scaleX = 1f - pull * 0.008f
        }
}
