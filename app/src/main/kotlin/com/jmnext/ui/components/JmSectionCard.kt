package com.jmnext.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jmnext.ui.theme.JmTheme
import com.jmnext.ui.theme.SurfaceCraft
import com.jmnext.ui.theme.Spacing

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
    GlassSurface(modifier = modifier.fillMaxWidth(), level = GlassLevel.Card) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(contentSpacing),
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = c.text)
            content()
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
