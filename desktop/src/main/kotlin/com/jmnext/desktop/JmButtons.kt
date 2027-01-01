package com.jmnext.desktop

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.Button as NexioButton
import com.haooz.nexioui.button.ButtonColors as NexioButtonColors
import com.haooz.nexioui.button.ButtonDefaults as NexioButtonDefaults
import com.haooz.nexioui.theme.NexioTheme

/**
 * 桌面端主操作按钮。
 *
 * 2.7.0 起与 Android 对齐：所有 Material3 Button 收口到 NexioUI 的连续圆角主按钮，
 * 不再逐页配置 ButtonDefaults。
 */
@Composable
fun JmPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    NexioButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = NexioButtonDefaults.buttonColorsPrimary(),
        content = content,
    )
}

/**
 * 桌面端文本按钮：用 NexioUI Button 的透明容器实现，保留 RowScope 内容槽，
 * 这样可以直接替换 Material3 TextButton，而不要求调用方先改成字符串 API。
 */
@Composable
fun JmTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit,
) {
    NexioButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = NexioButtonColors(
            color = Color.Transparent,
            disabledColor = Color.Transparent,
            contentColor = NexioTheme.colorScheme.primary,
            disabledContentColor = NexioTheme.colorScheme.disabledOnSurface,
        ),
        insideMargin = contentPadding,
        content = content,
    )
}
