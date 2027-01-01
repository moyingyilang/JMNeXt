package com.jmnext.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Typeface
import com.haooz.nexioui.theme.NexioColorScheme
import com.haooz.nexioui.theme.NexioDarkColorScheme
import com.haooz.nexioui.theme.NexioLightColorScheme
import com.haooz.nexioui.theme.NexioTextStyles
import com.haooz.nexioui.theme.NexioTheme

/**
 * 桌面端主题。
 *
 * 2.7.0 起跟随 Android 切到 NexioUI：WindowGlass 并入 Nexio，Miuix 保留，
 * 语义色与字阶通过 [NexioTheme] 交给 NexioUI 控件，MaterialTheme 只负责桌面原有的
 * 面板、圆角与文字层级。
 */

/** 把 NexioUI 色板投影成 MaterialTheme 的 M3 色板；桌面仍透出壁纸，所以背景保持透明。 */
private fun NexioColorScheme.toM3Scheme(dark: Boolean, surfaceAlpha: Float): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        background = Color.Transparent,
        onBackground = onBackground,
        surface = surface.copy(alpha = surfaceAlpha),
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        outline = outline,
        outlineVariant = dividerLine,
        error = error,
        onError = Color.White,
        surfaceContainerLow = surfaceContainer,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest,
    )
}

/** 与 Android 一样把桌面端的 TypeScale 投影给 NexioUI 控件，并统一使用系统 CJK 字体。 */
private fun nexioTextStyles(spec: JmSpec, cjk: FontFamily?): NexioTextStyles {
    val base = NexioTextStyles()
    val t = spec.type
    fun androidx.compose.ui.text.TextStyle.named(fontSize: androidx.compose.ui.unit.TextUnit, weight: FontWeight) =
        copy(fontSize = fontSize, fontWeight = weight, fontFamily = cjk)

    return base.copy(
        main = base.main.named(t.body, t.bodyWeight),
        paragraph = base.paragraph.named(t.body, t.bodyWeight),
        body1 = base.body1.named(t.body, t.bodyWeight),
        body2 = base.body2.named(t.label, t.bodyWeight),
        button = base.button.named(t.body, t.subtitleWeight),
        footnote1 = base.footnote1.named(t.label, t.bodyWeight),
        footnote2 = base.footnote2.named(t.caption, t.bodyWeight),
        headline1 = base.headline1.named(t.subtitle, t.subtitleWeight),
        headline2 = base.headline2.named(t.body, t.subtitleWeight),
        subtitle = base.subtitle.named(t.label, t.subtitleWeight),
        title1 = base.title1.named(t.display, t.titleWeight),
        title2 = base.title2.named(t.title, t.titleWeight),
        title3 = base.title3.named(t.subtitle, t.subtitleWeight),
        title4 = base.title4.named(t.body, t.subtitleWeight),
    )
}

@Composable
fun BlogTheme(
    dark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    // 深浅色的优先级：用户显式选过 → 用用户的；没选过 → 跟随系统。
    // 之前这里直接用 isSystemInDarkTheme()，于是外观页切深浅色**完全没反应** ——
    // 外观页改的是 Appearance.dark，而主题读的是系统值，两者不通。
    val systemDark = isSystemInDarkTheme()
    val useDark = if (Appearance.userChoseDark) Appearance.dark else systemDark
    val jmSpec = JmSpecs.of(Appearance.style)

    val nexioScheme = if (useDark) NexioDarkColorScheme else NexioLightColorScheme
    val scheme = nexioScheme.toM3Scheme(useDark, Appearance.effectiveAlpha)

    // 字号也照博客：正文 1rem(16sp) 上下、辅助文字 0.85/0.78rem
    // 汉字要靠一个**确定含中日韩字形**的字体族，不能只依赖 FontFamily.Default：
    // Windows 的默认字体（Segoe UI）不含汉字，fallback 可能挑到不含汉字的字体（显示成方框），
    // 也可能挑到日文字体 —— 汉字会按日式写法渲染（比如"直""骨"这类字的形态）。两者都属于"汉字显示有毛病"。
    val cjk = cjkFontFamily()
    val typography = Typography(
        titleMedium = MaterialTheme.typography.titleMedium.copy(
            fontFamily = cjk,
            fontSize = jmSpec.type.title,
            fontWeight = FontWeight.SemiBold,
        ),
        bodyMedium = MaterialTheme.typography.bodyMedium.copy(fontFamily = cjk, fontSize = jmSpec.type.body, lineHeight = 22.sp),
        bodySmall = MaterialTheme.typography.bodySmall.copy(fontFamily = cjk, fontSize = jmSpec.type.label, lineHeight = 20.sp),
        labelSmall = MaterialTheme.typography.labelSmall.copy(fontFamily = cjk, fontSize = jmSpec.type.caption),
        // 其余样式也统一到同一字体族：否则大标题、按钮文字等会退回默认字体，汉字又可能出问题
        displayLarge = MaterialTheme.typography.displayLarge.copy(fontFamily = cjk),
        displayMedium = MaterialTheme.typography.displayMedium.copy(fontFamily = cjk),
        displaySmall = MaterialTheme.typography.displaySmall.copy(fontFamily = cjk),
        headlineLarge = MaterialTheme.typography.headlineLarge.copy(fontFamily = cjk),
        headlineMedium = MaterialTheme.typography.headlineMedium.copy(fontFamily = cjk),
        headlineSmall = MaterialTheme.typography.headlineSmall.copy(fontFamily = cjk),
        // 四档层级与手机端一致：页标题 24 / 区块 17 / 正文 15 / 说明 12.5
        titleLarge = MaterialTheme.typography.titleLarge.copy(
            fontFamily = cjk,
            fontSize = jmSpec.type.display,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 32.sp,
        ),
        titleSmall = MaterialTheme.typography.titleSmall.copy(fontFamily = cjk),
        bodyLarge = MaterialTheme.typography.bodyLarge.copy(
            fontFamily = cjk,
            fontSize = jmSpec.type.subtitle,
            lineHeight = 24.sp,
        ),
        labelLarge = MaterialTheme.typography.labelLarge.copy(fontFamily = cjk),
        labelMedium = MaterialTheme.typography.labelMedium.copy(fontFamily = cjk),
    )

    androidx.compose.runtime.CompositionLocalProvider(LocalJmSpec provides jmSpec) {
        MaterialTheme(
            colorScheme = scheme,
            shapes = Shapes(
                extraSmall = RoundedCornerShape(jmSpec.radius.xs),
                small = RoundedCornerShape(jmSpec.radius.sm),
                medium = RoundedCornerShape(jmSpec.radius.md),
                large = RoundedCornerShape(jmSpec.radius.lg),
            ),
            typography = typography,
        ) {
            // NexioUI 控件与 MaterialTheme 共用同一份语义色与字阶。
            NexioTheme(
                isDark = useDark,
                colorScheme = nexioScheme,
                textStyles = nexioTextStyles(jmSpec, cjk),
            ) {
                // 壁纸铺在最底层，上面所有面板是半透明的，于是形成玻璃观感
                Box(Modifier.fillMaxSize()) {
                    WallpaperLayer()
                    // 内容整体落在一块玻璃面板上：Android 每一页都是面板，
                    // 桌面端之前把文字直接铺在壁纸上，配浅色壁纸时读不清。
                    // 留 10dp 边让壁纸从四周透出来，玻璃感才成立。
                    androidx.compose.foundation.layout.Box(
                        Modifier
                            .fillMaxSize()
                            .padding(Spacing.md),
                    ) {
                        JmSurface(
                            modifier = Modifier.fillMaxSize(),
                            level = 1,
                            // 有壁纸模糊的玻璃风格要更透一点，让壁纸颜色参与；实心风格接近不透明
                            fillAlpha = if (Appearance.style.blurWallpaper) 0.82f else 0.95f,
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(jmSpec.radius.xl),
                        ) {
                            content()
                        }
                    }
                }
            }
        }
    }
}

/**
 * 选一个含中日韩字形的系统字体族。
 *
 * 为什么要显式选：`FontFamily.Default` 在桌面端等于系统默认字体，Windows 上是 Segoe UI（不含汉字），
 * 于是 fallback 要么找不到字形（方框），要么落到日文字体上（汉字按日式写法渲染）。这两者都是"汉字显示有毛病"。
 *
 * 候选按平台给，取到第一个能加载的；都取不到就返回 null，让 Compose 用默认字体（至少不比现在差）。
 * 用 Skiko 的 FontMgr 按**字体名**查系统字体，再用 Compose Desktop 的 Typeface 包装成 FontFamily。
 */
private fun cjkFontFamily(): FontFamily? = runCatching {
    val os = System.getProperty("os.name").orEmpty().lowercase()
    val names = when {
        os.contains("win") -> listOf("Microsoft YaHei UI", "Microsoft YaHei", "SimHei", "SimSun")
        os.contains("mac") -> listOf("PingFang SC", "Hiragino Sans GB", "STHeiti", "Heiti SC")
        else -> listOf(
            "Noto Sans CJK SC", "Source Han Sans SC", "Noto Sans SC",
            "WenQuanYi Micro Hei", "Droid Sans Fallback", "DejaVu Sans",
        )
    }
    val mgr = org.jetbrains.skia.FontMgr.default
    val sk = names.firstNotNullOfOrNull { name ->
        runCatching { mgr.matchFamilyStyle(name, org.jetbrains.skia.FontStyle.NORMAL) }.getOrNull()
    } ?: return@runCatching null
    FontFamily(androidx.compose.ui.text.platform.Typeface(sk))
}.getOrNull()
