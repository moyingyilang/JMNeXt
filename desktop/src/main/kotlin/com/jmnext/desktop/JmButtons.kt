package com.jmnext.desktop

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.haooz.nexioui.button.Button as NexioButton
import com.haooz.nexioui.button.ButtonDefaults as NexioButtonDefaults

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
