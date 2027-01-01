package com.jmnext.ui.theme

import androidx.annotation.StringRes
import com.jmnext.LiteFeatures
import androidx.compose.animation.core.Easing
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 四套可选风格。
 *
 * 2.7.0 起，WindowGlass 并入 [Nexio]（NexioUI 主题 / 控件体系）；
 * [Miuix] 作为独立的 HyperOS 取向保留，不被合并删除。
 *
 *  - [Nexio]：NexioUI 主题 / 控件体系（Miuix 几何 + 实心卡片）
 *  - [Miuix]：独立的 HyperOS 大圆角实心卡片风格
 *  - [FlatBlur]：只留高斯模糊的玻璃变体
 *  - [Material]：Google Material You 3（颜色角色 + 动态取色）
 */
enum class ThemeStyle(
    val label: String,
    @StringRes val taglineRes: Int,
) {
    Nexio(
        label = "Nexio",
        taglineRes = com.jmnext.R.string.style_nexio_tag,
    ),
    Miuix(
        label = "Miuix",
        taglineRes = com.jmnext.R.string.style_miuix_tag,
    ),
    FlatBlur(
        label = "FlatBlur",
        taglineRes = com.jmnext.R.string.style_flat_tag,
    ),
    Material(
        label = "Material",
        taglineRes = com.jmnext.R.string.style_material_tag,
    ),
    ;

    companion object {
        /** 2.7.0 起默认是 [Nexio]：WindowGlass 已并入这一套；Miuix 仍作为独立风格保留。 */
        val Default = Nexio

        /** 从持久化的名字还原，认不出来就用默认 —— 不因为一个脏值让应用起不来。 */
        fun fromName(name: String?): ThemeStyle =
            entries.firstOrNull { it.name == name } ?: Default
    }
}

/** 圆角尺度。同一套风格内所有圆角都从这里取，避免出现「随手写 14dp」的散值。 */
data class RadiusScale(
    val xs: Dp,
    val sm: Dp,
    val md: Dp,
    val lg: Dp,
    val xl: Dp,
)

/**
 * 表面工艺 —— 决定一块「卡片」到底怎么画。
 *
 * 五种取值不是渐变关系，而是五种不同的做法，[com.jmnext.ui.components.GlassSurface]
 * 与 [com.jmnext.ui.components.AmbientBackdrop] 按它分支：
 *
 *  - [Acrylic]：半透明填充 + 背景模糊 + 发丝描边 + 上缘高光 + 颗粒（WindowGlass）
 *  - [Glass]：更低不透明度 + 强调色薄染 + 亮边（Translucent）
 *  - [Blur]：干净半透明填充 + 更重的背景模糊，**没有**描边/高光/颗粒/染色（FlatBlur）
 *  - [Card]：近实心、大圆角、**没有描边**（Miuix）
 *  - [Tonal]：实心色调分层，靠 M3 的 surfaceContainer 角色区分层级（Material）
 */
enum class SurfaceCraft { Acrylic, Glass, Blur, Card, Tonal }

/**
 * 表面参数。
 *
 * [fillAlphaScale] 是**乘在调色板 alpha 上的倍数**而不是绝对值：调色板里
 * 深浅色各自已经有一套不透明度（那是设计的一部分），风格只在此基础上做整体增减。
 */
/**
 * 按压反馈的三档（2.4.0，对齐 Miuix 的 `pressFeedbackType`）。
 *
 * - [None]：纯展示容器，按下去不该有"可点"的暗示
 * - [Sink]：下沉 —— 缩放 0.97~0.99，像按下一块实体
 * - [Highlight]：高亮 —— 不缩放，只把表面提亮一档（Material 的 tonal 卡片用这个）
 *
 * 之前全应用只有"缩放 0.97"这一种，等于把别人的一档当成了全部。
 */
enum class PressFeedback { None, Sink, Highlight }

data class SurfaceSpec(
    val craft: SurfaceCraft,
    val fillAlphaScale: Float,
    /** 强调色薄染强度 0..1。Windhawk 的 Translucent 系会把强调色铺在窗口上，这里同理。 */
    val accentTint: Float,
    /** 发丝描边宽度，0dp = 不画描边（Miuix / Material / FlatBlur 都不画）。 */
    val hairline: Dp,
    /** 上缘高光：玻璃厚度的反光，实心与平面化风格不需要。 */
    val innerHighlight: Boolean,
    /**
     * 底（壁纸）的饱和度倍数（Acrylic 的 `saturate()`），1f = 不改。
     *
     * 真实 Acrylic 在模糊之后还会提饱和度：模糊会把相邻像素平均掉，颜色随之发灰，
     * 不提饱和度的话玻璃看起来是脏的灰而不是通透的彩色。
     *
     * **只在用户自己开了壁纸模糊时才应用**（见 `backdropFrosting`）：
     * 没有做磨砂的时候，壁纸就该原样不动 —— 这是 1.4.0 踩过的坑。
     */
    val backdropSaturate: Float,
    /**
     * 颗粒质感强度 0..1，Acrylic 的噪点层。
     *
     * 只在底**真的有纹理**（用户开了壁纸）时才画：颗粒的物理含义是「毛玻璃把背后的细节
     * 散射成微小亮点」，背后是平滑渐变时它没有对应物，画上去只是脏。
     * 见 [com.jmnext.ui.components.GlassSurface]。
     */
    val noise: Float,
    /** [GlassLevel] 三档对应的投影：Card / Raised / Flyout。 */
    val shadows: List<Dp>,
    /** 按下时的缩放（Miuix 的弹性手感），1f = 不缩放。 */
    val pressScale: Float = 1f,
    /** 按压反馈类型；与 [pressScale] 配合：None 时忽略缩放。 */
    val pressFeedback: PressFeedback = PressFeedback.Sink,
) {
    fun shadowOf(level: Int): Dp = shadows.getOrElse(level) { shadows.lastOrNull() ?: 0.dp }
}

/** 字号与字重。风格之间字号差异不大，但**字重**差异决定了「像谁」。 */
data class TypeScale(
    val display: TextUnit,
    val title: TextUnit,
    val subtitle: TextUnit,
    val body: TextUnit,
    val label: TextUnit,
    val caption: TextUnit,
    val titleWeight: FontWeight,
    val subtitleWeight: FontWeight,
    val bodyWeight: FontWeight,
    val lineHeightFactor: Float,
)

/**
 * 动效性格。**与 [ThemeStyle] 正交** ——「界面像谁」和「动起来是什么手感」是两件事，
 * 用户可能喜欢 HyperOS 的实心卡片，却想要 Plasma 那种柔和的过渡。
 *
 * - [Standard]：本应用原来的动效，时长偏短、曲线偏「标准」，切换干脆。
 * - [Plasma]：仿 KDE Plasma。KDE 的界面动效基本就是 Qt 的 `QEasingCurve` ——
 *   出现用 `OutCubic`、消失用 `InCubic`，时长取 Kirigami 的 long/veryLong（200/400ms）。
 *   表现出来是起步快、收尾长、位移更柔，不像原来那样「啪」地换掉。
 */
enum class MotionStyle(
    @StringRes val labelRes: Int,
    @StringRes val taglineRes: Int,
) {
    Standard(com.jmnext.R.string.motion_fast, com.jmnext.R.string.motion_fast_desc),
    Plasma(com.jmnext.R.string.motion_medium, com.jmnext.R.string.motion_medium_desc),
    HyperOS(com.jmnext.R.string.motion_slow, com.jmnext.R.string.motion_slow_desc),
    ;

    companion object {
        val Default = Standard
        fun fromName(name: String?): MotionStyle =
            entries.firstOrNull { it.name == name } ?: Default
    }
}

/** 动效参数。Miuix 的弹性手感不是靠时长，而是靠 spring，因此单独一个开关。 */
data class MotionSpec(
    val fast: Int,
    val base: Int,
    val slow: Int,
    val springy: Boolean,
    /** 进入（出现）曲线。 */
    val enter: Easing = JmEasing.fluent,
    /** 退出（消失）曲线。 */
    val exit: Easing = JmEasing.standard,
) {
    /**
     * 换成 Plasma 的时长与曲线，**保留该风格自己的弹性开关**。
     *
     * 时长取 Kirigami 的单位：longDuration = 200ms、veryLongDuration = 400ms。
     */
    fun asPlasma(): MotionSpec = copy(
        fast = 150,
        base = 250,
        slow = 420,
        enter = JmEasing.outCubic,
        exit = JmEasing.inCubic,
    )

    /**
     * 换成 HyperOS 的节奏。
     *
     * 三个特征，都是照着"前后关系"调的：
     *  1. **时长更长**（350/500ms）：层次变化要看得清，太短就只剩"闪一下"；
     *  2. **曲线收尾更缓**（`hyperOS` 曲线：起步快、尾巴长），像是被推到位后稳住；
     */
    fun asHyperOS(): MotionSpec = copy(
        fast = 200,
        base = 350,
        slow = 500,
        enter = JmEasing.hyperOS,
        exit = JmEasing.hyperOSOut,
    )
}

/**
 * 一套完整风格。配色不在里面 —— 配色由 [JmTheme] 按「风格 + 深浅色 + 动态取色」算出来，
 * 因为深浅色是正交的一维（五套风格 × 深浅两色 = 十个组合），塞进这里会变成十个实例。
 */
data class JmSpec(
    val style: ThemeStyle,
    val radius: RadiusScale,
    val surface: SurfaceSpec,
    val type: TypeScale,
    val motion: MotionSpec,
    /**
     * 壁纸上的遮罩强度 0..1。
     *
     * 有壁纸时文字必须还能读：玻璃越透，底就越需要压暗/压亮一层。
     * Material/Miuix 的表面本身是实心的，只需要很轻的遮罩。
     */
    val wallpaperScrim: Float,
    /**
     * 环境底上那三团径向光晕的强度 0..1，0 = 纯平色底。
     *
     * 光晕是博客那套 Acrylic 的做法：渐变底 + 三团光斑，给玻璃提供可采样的层次。
     * **实心体系不该有它，而且有了就不像自己**：Material You 3 的底色是平的 `surface`
     * （层级全靠 surfaceContainer 的色调阶梯），HyperOS 的列表页也是纯灰底。
     * 给它们铺一层 45% 强调色的光晕，就变成「实心卡片浮在一片彩色雾上」。
     */
    val backdropGlow: Float,
)

/** 当前生效的风格参数。拿不到直接抛异常 —— 忘包 JmTheme 的问题不该被静默吞掉。 */
val LocalJmSpec = staticCompositionLocalOf<JmSpec> {
    error("JmSpec 尚未提供：请用 JmTheme { ... } 包裹内容")
}

/**
 * 五套风格的参数表。
 *
 * 数值来源分两类，注释里逐条注明：
 *  - **有出处**：Windows 11 的窗口圆角是 8px、控件 4px（Fluent 设计规范）；Material 3 的
 *    圆角阶梯是 4/8/12/16/28；这两条是公开规范，直接照搬。
 *  - **按观感定的**：不透明度、模糊半径、颗粒强度这些没有公开规范可依（Windhawk 的 mod
 *    也是给滑杆让人自己拖），取值以「在真机上肉眼可辨」为准，并写进 CHANGELOG 供对账。
 */
object Styles {

    /**
     * Nexio：WindowGlass 并入 NexioUI 后的风格；Miuix 本身仍独立保留。
     *
     * - 几何沿用 WindowGlass 的 8/10/12/16/20，保留原来「大圆角但不夸张」的比例
     * - 表面由 SoftGlass 绘制（NexioUI 的玻璃卖点）；`Card` 只用来沿用连续圆角形状
     * - 字阶、弹性按压沿用 HyperOS 的手感，颜色与控件由 NexioUI 主题接管
     */
    val nexio = JmSpec(
        style = ThemeStyle.Nexio,
        radius = RadiusScale(xs = 8.dp, sm = 10.dp, md = 12.dp, lg = 16.dp, xl = 20.dp),
        surface = SurfaceSpec(
            craft = SurfaceCraft.Card,
            fillAlphaScale = 1f,
            accentTint = 0f,
            hairline = 1.dp,
            innerHighlight = true,
            backdropSaturate = Glass.SATURATION,
            noise = 0.35f,
            shadows = listOf(0.dp, 0.dp, 0.dp),
            pressScale = 0.97f,
            pressFeedback = PressFeedback.Sink,
        ),
        type = TypeScale(
            // 2.7.0 反馈：NexioUI 默认 32/24/20/17 在这台设备上偏大，回落到项目原字阶。
            display = FontSize.display, title = FontSize.title, subtitle = FontSize.subtitle,
            body = FontSize.body, label = FontSize.label, caption = FontSize.caption,
            titleWeight = FontWeight.Bold, subtitleWeight = FontWeight.SemiBold,
            bodyWeight = FontWeight.Medium, lineHeightFactor = 1.45f,
        ),
        motion = MotionSpec(150, 240, 360, springy = true),
        wallpaperScrim = 0.46f,
        backdropGlow = 0f,
    )

    /** Miuix：独立的 HyperOS 大圆角实心卡片风格，与 Nexio 并存。 */
    val miuix = JmSpec(
        style = ThemeStyle.Miuix,
        radius = RadiusScale(xs = 4.dp, sm = 8.dp, md = 12.dp, lg = 16.dp, xl = 24.dp),
        surface = SurfaceSpec(
            craft = SurfaceCraft.Card,
            fillAlphaScale = 1f,
            accentTint = 0f,
            hairline = 1.dp,
            innerHighlight = false,
            backdropSaturate = 1f,
            noise = 0f,
            shadows = listOf(0.dp, 0.dp, 0.dp),
            pressScale = 0.97f,
            pressFeedback = PressFeedback.Sink,
        ),
        type = TypeScale(
            display = 32.sp, title = 24.sp, subtitle = 20.sp,
            body = 17.sp, label = 14.sp, caption = 11.sp,
            titleWeight = FontWeight.Bold, subtitleWeight = FontWeight.SemiBold,
            bodyWeight = FontWeight.Medium, lineHeightFactor = 1.45f,
        ),
        motion = MotionSpec(150, 240, 360, springy = true),
        wallpaperScrim = 0.46f,
        backdropGlow = 0f,
    )

    /**
     * FlatBlur 的玻璃底。它不再作为独立风格出现，只被 [flatBlur] 继承：
     * 圆角、字阶、动效保持 WindowGlass 的原值，材质在下面改成纯磨砂。
     */
    private val glassBase = JmSpec(
        style = ThemeStyle.FlatBlur,
        radius = RadiusScale(xs = 8.dp, sm = 10.dp, md = 12.dp, lg = 16.dp, xl = 20.dp),
        surface = SurfaceSpec(
            craft = SurfaceCraft.Acrylic,
            fillAlphaScale = 1f,
            accentTint = 0f,
            hairline = 1.dp,
            innerHighlight = true,
            backdropSaturate = Glass.SATURATION,
            noise = 0.6f,
            shadows = listOf(0.dp, 0.dp, 0.dp),
        ),
        type = TypeScale(
            display = FontSize.display, title = FontSize.title, subtitle = FontSize.subtitle,
            body = FontSize.body, label = FontSize.label, caption = FontSize.caption,
            titleWeight = FontWeight.SemiBold, subtitleWeight = FontWeight.Medium,
            bodyWeight = FontWeight.Normal, lineHeightFactor = 1.52f,
        ),
        motion = MotionSpec(Motion.FAST, Motion.BASE, Motion.SLOW, springy = true),
        wallpaperScrim = 0.34f,
        backdropGlow = 1f,
    )

    /**
     * FlatBlur = **纯磨砂的 WindowGlass**（用户 2.4.0 的定性）。
     *
     * 唯一区别在材质 —— 没有颗粒、没有内高光，饱和度低一档，只留模糊和一条发丝边。
     */
    val flatBlur = glassBase.copy(
        style = ThemeStyle.FlatBlur,
        surface = glassBase.surface.copy(
            craft = SurfaceCraft.Blur,
            noise = 0f,
            innerHighlight = false,
            backdropSaturate = 1.25f,
        ),
    )

    /**
     * Material You 3：颜色**完全**交给 M3 的角色体系（见 [com.jmnext.ui.theme.toJmPalette]），
     * 这里只定几何与排版。
     */
    val material = JmSpec(
        style = ThemeStyle.Material,
        // 对齐 M3 shape scale：none 0 / xs 4 / sm 8 / md 12 / lg 16 / xl 28
        radius = RadiusScale(xs = 4.dp, sm = 8.dp, md = 12.dp, lg = 16.dp, xl = 28.dp),
        surface = SurfaceSpec(
            craft = SurfaceCraft.Tonal,
            fillAlphaScale = 1f,
            accentTint = 0f,
            hairline = 0.dp,
            innerHighlight = false,
            backdropSaturate = 1f,
            noise = 0f,
            // 浮起与浮层按 M3 elevation level 留投影（level1 ≈ 1dp、level3 ≈ 6dp）
            shadows = listOf(0.dp, 1.dp, 6.dp),
            pressFeedback = PressFeedback.Highlight,
        ),
        type = TypeScale(
            // 对齐 M3 typescale：display 28 / title 22 / body 16 / label 14 / caption 12
            display = 28.sp, title = 22.sp, subtitle = 16.sp,
            body = 16.sp, label = 14.sp, caption = 12.sp,
            titleWeight = FontWeight.Medium, subtitleWeight = FontWeight.Medium,
            bodyWeight = FontWeight.Normal, lineHeightFactor = 1.50f,
        ),
        motion = MotionSpec(100, 200, 300, springy = false),
        wallpaperScrim = 0.52f,
        backdropGlow = 0f,
    )

    fun of(style: ThemeStyle): JmSpec =
        // lite 折叠成唯一的纯色风格；判断是编译期常量，另两套规格会被 R8 整段删掉。
        if (LiteFeatures.ENABLED) {
            miuix
        } else {
            when (style) {
                ThemeStyle.Nexio -> nexio
                ThemeStyle.Miuix -> miuix
                ThemeStyle.FlatBlur -> flatBlur
                ThemeStyle.Material -> material
            }
        }
}
