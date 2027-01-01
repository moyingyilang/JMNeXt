package com.jmnext.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jmnext.ui.theme.JmTheme
import com.jmnext.ui.theme.SurfaceCraft
import com.jmnext.ui.theme.Spacing
import com.jmnext.ui.theme.ThemeStyle
import com.jmnext.ui.theme.Radius
import com.jmnext.ui.theme.jmShape
import com.haooz.nexioui.card.Card as NexioCard

/**
 * 分组卡片：设置页、关于页、详情页的信息块共用这一个。
 *
 * 为什么要抽（2.3.4.x）：此前 `SettingCard`（设置页）与 `InfoCard`（关于页）是两份
 * 几乎一样的私有实现，差异只有「标题下面有没有 8dp 间距」——这正是"拼出来的"来源：
 * 同一类容器在不同页面各写一遍，时间一长就会漂移。
 *
 * 约定：标题用 `titleMedium`、内边距 `Spacing.lg`、标题与内容间距 `Spacing.sm`。
 * 需要更紧凑的页面请用参数显式声明，不要复制一份。
 */
@Composable
fun JmSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    contentSpacing: androidx.compose.ui.unit.Dp = Spacing.sm,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = JmTheme.colors
    if (JmTheme.spec.style == ThemeStyle.Miuix) {
        // Miuix 是实心卡片；Nexio 走 GlassSurface 的 SoftGlass 玻璃表面。
        NexioCard(modifier = modifier.fillMaxWidth(), cornerRadius = JmTheme.spec.radius.lg) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(contentSpacing),
            ) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = c.text)
                content()
            }
        }
    } else {
        GlassSurface(
            cornerRadius = com.jmnext.ui.theme.Radius.lg,modifier = modifier.fillMaxWidth(), level = GlassLevel.Card) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(contentSpacing),
            ) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = c.text)
                content()
            }
        }
    }
}

/**
 * 一行「标签 + 值」。
 *
 * 分层手段按材质分：实心卡片（Miuix）靠 1px 分隔线，玻璃/tonal 靠间距 —— 这段判断
 * 此前在两个页面各写了一遍，现在只有一处。
 */
@Composable
fun JmInfoRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val c = JmTheme.colors
    // 分层手段按材质分：实心卡片（Miuix）靠 1px 分隔线，玻璃/tonal 靠间距与色阶。
    val miuix = JmTheme.spec.surface.craft == SurfaceCraft.Card
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .then(
                if (miuix) {
                    Modifier.drawBehind {
                        drawLine(
                            color = c.stroke,
                            start = Offset(0f, 0f),
                            end = Offset(size.width, 0f),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                } else {
                    Modifier
                },
            )
            .padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = c.textSecondary,
            modifier = Modifier.weight(1f),
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium, color = c.text)
    }
}

/**
 * 无标题卡片：详情页的简介、下载入口、标签收藏、评论入口都是同一个形状。
 *
 * 之前每处都写 `GlassSurface(...) { Column/Row(Modifier.padding(...)) }`，内边距一会 12 一会 16，
 * 这就是"拼出来的"来源之一。现在统一：外层的水平留白由调用方给（列表页统一 16dp），
 * 卡片内部的 padding 固定走 [Spacing.md]，要更松用参数显式声明。
 */
@Composable
fun JmCard(
    modifier: Modifier = Modifier,
    level: GlassLevel = GlassLevel.Card,
    padding: androidx.compose.ui.unit.Dp = Spacing.md,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    tinted: Boolean = false,
    /** 需要更小圆角的场景（如通知卡）显式传；默认跟主题走。 */
    shape: androidx.compose.ui.graphics.Shape? = null,
    cornerRadius: androidx.compose.ui.unit.Dp? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (JmTheme.spec.style == ThemeStyle.Miuix && shape == null) {
        NexioCard(
            modifier = modifier.fillMaxWidth(),
            cornerRadius = JmTheme.spec.radius.lg,
            insideMargin = PaddingValues(padding),
            onClick = onClick,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = verticalArrangement,
                content = content,
            )
        }
    } else {
        GlassSurface(
            modifier = modifier.fillMaxWidth(),
            level = level,
            shape = shape ?: jmShape(Radius.lg),
            cornerRadius = cornerRadius ?: Radius.lg,
            tinted = tinted,
            onClick = onClick,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(padding),
                verticalArrangement = verticalArrangement,
                content = content,
            )
        }
    }
}

/**
 * HyperOS/Miuix 的设置分组（2.4.0 起用于设置页）。
 *
 * 和 [JmSectionCard] 的区别是**没有卡片**：分组标题在面上，下面是整幅列表行，
 * 行与行之间只有 1px 分隔线。Miuix 的系统设置就是这么排的 —— 一屏里不会有
 * 十几张带圆角的卡片，信息密度和"行"的读法都靠留白与分隔线建立。
 *
 * 卡片更适合"内容分组"（详情页的简介、关于页的信息块）；设置项这种**长列表**用扁平分组。
 */
/**
 * 设置分组已经给了左右 16dp 的外边距；分组内的 NexioUI 偏好行若再吃默认 16dp
 * insideMargin，就会变成 32dp 缩进。由 [JmSettingsSection] 注入「已在外层留白」。
 */
val LocalSettingsRowInsideMargin = androidx.compose.runtime.compositionLocalOf<PaddingValues?> { null }

@Composable
fun JmSettingsSection(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = JmTheme.colors
    Column(modifier = modifier.fillMaxWidth().padding(top = Spacing.lg)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = c.textSecondary,
            modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
        )
        CompositionLocalProvider(
            LocalSettingsRowInsideMargin provides PaddingValues(horizontal = 0.dp, vertical = 16.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg),
                content = content,
            )
        }
    }
}
