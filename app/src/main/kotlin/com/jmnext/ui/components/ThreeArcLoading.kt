package com.jmnext.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * 三段圆弧加载：顺时针、每步 120°，看得到的是「圆点 -> 拉成弧 -> 收回圆点」的脉冲。
 *
 * 起止都是三粒圆点（间隔 120°）：每步前进 120° 后，三点组成的集合与初始态完全一样
 * —— 三个点绕圆心转 120° 刚好落在彼此的位置上 —— 所以首尾看不出「跳了一格」，
 * 只会看到圆点先长成弧、再缩回圆点，缩回时那粒点正好落到相邻点的位置上。
 *
 * 时间线（与设计稿对齐，参数集中在下面常量里）：
 * - 周期 1000ms：动作 750ms + 停顿 250ms；
 * - u < 0.5：只让前端前进（0° -> 120°），后端不动，弧越拉越长；
 * - u >= 0.5：前端到位，后端追上来，弧收回 0°（只剩圆头）；
 * - 缓动统一 smoothstep，起止都软。
 *
 * 关于「弧长 0」：drawArc 的 sweep 为 0 时什么都不画，所以这里单独画圆点；
 * 圆点半径就是线宽的一半，和圆头线帽的观感一致，不会在弧与点之间跳大小。
 *
 * 放置位置待定（Android 的 ui/components 与桌面端都能直接编译）：
 * 本文件只依赖 compose.foundation + animation-core，不依赖 material3，
 * 颜色由调用方传入，避免把主题耦合进自绘组件。
 */
@Composable
fun ThreeArcLoading(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    strokeRatio: Float = 0.06f,
    shortDeg: Float = 0f,
) {
    val transition = rememberInfiniteTransition(label = "ThreeArcLoading")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        // 用线性驱动跑满整个周期，再把进度夹到 1 实现停顿：
        // 停顿不是另一段动画，而是「值不再变」，少一个状态就少一处不同步。
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = CYCLE_MS, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )

    Canvas(modifier.size(size)) {
        val u = (phase * CYCLE_MS / ACTION_MS).coerceIn(0f, 1f)

        // pe：前端走过的比例；ps：后端走过的比例。
        // 前端永远 >= 后端，弧长因此只增不减、再收回，不出现「先缩后长」的倒放感。
        val pe = if (u < 0.5f) smoothStep(u * 2f) else 1f
        val ps = if (u < 0.5f) 0f else smoothStep(u * 2f - 1f)

        val d = this.size.minDimension
        val strokePx = d * strokeRatio
        // 描边以路径为中心，半径要内缩半个线宽，否则圆弧会被画布裁掉一半
        val r = d / 2f - strokePx / 2f
        val stroke = Stroke(width = strokePx, cap = StrokeCap.Round)

        repeat(SEGMENTS) { i ->
            val start = STEP_DEG * i + STEP_DEG * ps
            val end = STEP_DEG * i + shortDeg + STEP_DEG * pe
            val sweep = end - start
            // Compose 的角度 0° 在 3 点钟方向、角度增大即顺时针，与设计稿坐标系一致。
            // start/end 故意不取模：跨 0° 时 sweep 超过 360° 也照样画对；
            // 先取模再相减反而会把 120° 算成 -240°。
            if (sweep < DOT_EPS_DEG) {
                // 收到 0° 时 drawArc 什么都不画，单独补一粒圆点
                val a = Math.toRadians(start.toDouble())
                drawCircle(
                    color = color,
                    radius = strokePx / 2f,
                    center = Offset(
                        center.x + r * cos(a).toFloat(),
                        center.y + r * sin(a).toFloat(),
                    ),
                )
            } else {
                drawArc(
                    color = color,
                    startAngle = start,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(center.x - r, center.y - r),
                    size = Size(r * 2f, r * 2f),
                    style = stroke,
                )
            }
        }
    }
}

/** 三段，间隔 120°，每步正好前进一段。 */
private const val SEGMENTS = 3
private const val STEP_DEG = 120f

/** 弧长小于这个角度就当圆点处理（避免 sweep 极小时的毛刺）。 */
private const val DOT_EPS_DEG = 0.01f

/** 动作时长（前段拉伸 + 后段收束）与整个周期；差值就是停顿。 */
private const val ACTION_MS = 750
private const val CYCLE_MS = 1000

/** 标准 smoothstep：两端一阶导为 0，起止都不会有「抽一下」。 */
private fun smoothStep(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
