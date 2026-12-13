package com.jmnext.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/**
 * HyperOS 风格的弹簧分档（2.3.4.x）。
 *
 * 依据见 `docs/MOTION-RESEARCH.md`：
 * - HyperOS 的按压反馈是**临界阻尼**——按下只缩一点、抬起立刻回位，不带过冲
 * - 跟手/吸附用轻微欠阻尼，松手后速度快、收尾干净
 * - 页面转场同样轻微欠阻尼，时长落在 250–300ms 量级
 *
 * 与旧的 `spring(dampingRatio = 0.55f)` 的区别：0.55 会明显弹两下，用在每次点击上
 * 会显得"廉价"，HyperOS 4 的方向正是收敛这种过量动画。
 */
object JmSpring {

    /** 按压：临界阻尼，不过冲。 */
    val press = spring<Float>(dampingRatio = 1f, stiffness = 800f)

    /** 吸附/快速切换：轻微欠阻尼。 */
    val snap = spring<Float>(dampingRatio = 0.9f, stiffness = 500f)

    /**
     * 页面转场：与共享元素同参，保证"一套节奏"。
     * 2.6.1.2 起直接取 M3 的 default spatial（0.8 / 380），见 [M3Motion]。
     */
    val page = M3Motion.defaultSpatial<Float>()

    /** 展开/收起：大范围变化，取 M3 的 slow spatial（0.8 / 200）。 */
    val expand = M3Motion.slowSpatial<Float>()

    /** 减少动效时全部退化为瞬时（保留 0 时长，避免"看似没响应"）。 */
    fun press(reduceMotion: Boolean) = if (reduceMotion) tween<Float>(0) else press
}
