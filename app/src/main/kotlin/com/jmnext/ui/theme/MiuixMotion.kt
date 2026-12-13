package com.jmnext.ui.theme

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * HyperOS / Miuix 侧的官方弹簧数值与交互常量。
 *
 * 这些不是拍脑袋定的，是从官方控件源码里取的**调校过的值**（Miuix 的 Switch / pressable /
 * overscroll 实现），所以同类控件直接复用同一组参数，手感和系统原生控件一致：
 *
 * | 场景 | dampingRatio | stiffness |
 * | --- | --- | --- |
 * | 滑块位移（胶囊、开关 thumb） | 0.7 | 987 |
 * | 滑块缩放（更弹一点） | 0.6 | 987 |
 * | 轨道颜色过渡（接近临界阻尼） | 0.99 | 438.6 |
 * | 越界回弹 | 1.0 | 280 |
 * | 手势 settle（临界阻尼、低刚度） | 1.0 | 146 |
 *
 * 两条**避坑**（也是这份规范里最容易被做错的两点）：
 *
 * 1. 不要全局用欠阻尼。按压与手势 settle 要临界阻尼（不过冲、干脆），
 *    只有切换、弹窗形变这类"展示性"小元素才允许轻微过冲（ζ 0.6–0.8）。
 *    全局压到 0.6 以下，整体会显得浮夸。
 * 2. 手势驱动的动画必须把**松手速度**作为种子（`Animatable.animateTo(initialVelocity=…)`），
 *    否则弹簧回弹和手指运动脱节 —— 那就不是"跟手"，只是"播放一段预设动画"。
 */
object MiuixMotion {

    /** 按压下沉幅度：按下缩到 94%。 */
    const val SINK = 0.94f

    /** 滑块位移：轻微欠阻尼，有回弹感。 */
    fun <T> thumbOffset(): SpringSpec<T> = spring(dampingRatio = 0.7f, stiffness = 987f)

    /** 滑块缩放：比位移更弹一档。 */
    fun <T> thumbScale(): SpringSpec<T> = spring(dampingRatio = 0.6f, stiffness = 987f)

    /** 轨道颜色过渡：几乎临界阻尼，颜色不过冲。 */
    fun <T> trackColor(): SpringSpec<T> = spring(dampingRatio = 0.99f, stiffness = 438.6f)

    /** 越界回弹（默认值即可，一般不用改）。 */
    fun <T> overscroll(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = 280f)

    /** 手势 settle：临界阻尼 + 低刚度（导航手势那类大位移用）。 */
    fun <T> gestureSettle(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = 146f)

    /** 按压沉降时长（配合 [SINK] 的过渡时长）。 */
    const val PRESS_SINK_MS = 320

    /** 弹窗进场：位移/缩放 300ms，遮罩淡入 300ms。 */
    const val DIALOG_MS = 300

    /** 弹窗进场缩放起点。 */
    const val DIALOG_SCALE_FROM = 0.8f

    /** 面板入场：位移 6dp、缩放 0.97、位移 400ms / 透明度 200ms。 */
    val PANEL_DISTANCE: Dp = 6.dp
    const val PANEL_SCALE_FROM = 0.97f
    const val PANEL_TRANSFORM_MS = 400
    const val PANEL_ALPHA_MS = 200
}
