package com.jmnext.ui.theme

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring

/**
 * Material 3 Expressive 的**官方弹簧令牌**（2025-05 起的 motion physics system）。
 *
 * 来源：
 * - 规范说明：<https://m3.material.io/styles/motion/overview/how-it-works>
 * - 弹簧数值：<https://android.googlesource.com/platform/frameworks/support/+/refs/heads/androidx-main/compose/material3/material3/src/commonMain/kotlin/androidx/compose/material3/tokens/ExpressiveMotionTokens.kt>
 *   （`SpringFastSpatialDamping = 0.6f / Stiffness = 800f` 等）
 *
 * 这套系统把运动分成**两类**，这是它和旧"时长 + 缓动"体系最大的不同：
 *
 * | 类别 | 管什么 | 能不能过冲 |
 * | --- | --- | --- |
 * | **spatial**（空间） | 位置、尺寸、缩放、旋转、圆角、形状变形 | 可以（ζ 0.6/0.8） |
 * | **effects**（效果） | 颜色、透明度、海拔 | **绝不**（ζ = 1.0，临界阻尼） |
 *
 * 为什么这条要写进代码而不是凭感觉：透明度过冲在视觉上是"闪一下"，
 * 颜色过冲是"先变色到别处再回来"，两者都会被读成渲染抖动而不是动效。
 * 之前项目里所有 `spring(dampingRatio = 0.72f, …)` 都不区分这两类。
 *
 * 档位选择（规范原文：fast 给小部件、default 给大多数转场、slow 给大的或整屏的）：
 * - 小部件（胶囊、图标、开关）→ [fastSpatial]
 * - 大多数（页面、列表、面板）→ [defaultSpatial]
 * - 整屏 / 大范围（展开区、对话框整体）→ [slowSpatial]
 */
object M3Motion {

    // ---- spatial：允许过冲 ----

    /** 小部件（ζ 0.6 / k 800）。 */
    fun <T> fastSpatial(): SpringSpec<T> = spring(dampingRatio = 0.6f, stiffness = 800f)

    /** 大多数转场（ζ 0.8 / k 380）。 */
    fun <T> defaultSpatial(): SpringSpec<T> = spring(dampingRatio = 0.8f, stiffness = 380f)

    /** 大范围 / 整屏（ζ 0.8 / k 200）。 */
    fun <T> slowSpatial(): SpringSpec<T> = spring(dampingRatio = 0.8f, stiffness = 200f)

    // ---- effects：临界阻尼，绝不过冲 ----

    /** 小部件的颜色/透明度（ζ 1.0 / k 3800）。 */
    fun <T> fastEffects(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = 3800f)

    /** 大多数颜色/透明度（ζ 1.0 / k 1600）。 */
    fun <T> defaultEffects(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = 1600f)

    /** 大范围颜色/透明度（ζ 1.0 / k 800）。 */
    fun <T> slowEffects(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = 800f)

    /**
     * 时长令牌（旧体系仍在被 tween 用着，数值取自同一规范）：
     * short2 100 / short4 200 / medium1 250 / medium2 300 / medium3 350 / long1 450。
     */
    object Duration {
        const val short2 = 100
        const val short4 = 200
        const val medium1 = 250
        const val medium2 = 300
        const val medium3 = 350
        const val long1 = 450
    }
}
