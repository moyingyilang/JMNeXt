package com.jmnext.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.haooz.nexioui.card.Card as NexioCard

/**
 * 桌面端的分组卡片。
 *
 * 与 Android 的 `JmSectionCard` 对应：同一个标题层级、同一组间距（全部来自 token），
 * 不再在页面里写 18dp / 6dp / 14dp / 5dp 这类一次性数值。
 */
@Composable
fun JmSectionCard(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = Spacing.xl)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        // 2.7.0：卡片容器交给 NexioUI 的连续圆角 Card；标题与内容排布仍保持桌面原有节奏。
        NexioCard(
            modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
            cornerRadius = Radius.md,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) { content() }
        }
    }
}

/** 与 Android 的 `JmInfoRow` 对应：标签用次级色，值用主色。 */
@Composable
fun JmInfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
