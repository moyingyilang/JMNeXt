package com.jmnext.ui.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.haooz.nexioui.button.Button as NexioButton
import com.haooz.nexioui.button.ButtonDefaults as NexioButtonDefaults

/**
 * 主操作按钮。
 *
 * 2.7.0 起 Android 端的主按钮统一走 NexioUI 的连续圆角 Button；
 * 需要次级/文本按钮时再加对应的包装，不在各页面重复配 ButtonDefaults。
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
