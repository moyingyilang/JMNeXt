package com.jmnext.ui.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import com.haooz.nexioui.button.Button as NexioButton
import com.haooz.nexioui.button.ButtonDefaults as NexioButtonDefaults
import com.haooz.nexioui.button.FlatIconButton as NexioFlatIconButton
import com.haooz.nexioui.button.FlatTextButton as NexioFlatTextButton
import com.jmnext.ui.theme.JmTheme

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

/**
 * 文本按钮：2.7.0 起走 NexioUI 的 FlatTextButton。
 *
 * 默认沿用页面强调色文字；背景仍是 NexioUI 的低透明度底，替换 Material3 TextButton
 * 时不会突然变成一整块主色按钮。
 */
@Composable
fun JmTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    textStyle: TextStyle? = null,
    textColor: Color? = null,
) {
    NexioFlatTextButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        textStyle = textStyle,
        textColor = textColor ?: JmTheme.colors.accent,
    )
}

/** 紧凑图标按钮：2.7.0 起用 NexioUI 的无 backdrop 版本，适合作工具栏/对话框按钮。 */
@Composable
fun JmIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    NexioFlatIconButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        content = content,
    )
}
