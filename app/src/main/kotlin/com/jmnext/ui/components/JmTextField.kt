package com.jmnext.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import com.haooz.nexioui.textfield.TextField as NexioTextField
import com.haooz.nexioui.theme.NexioTheme

/**
 * 文本输入框。
 *
 * 2.7.0 起走 NexioUI TextField；label 为空、只给 placeholder 时，把 placeholder 当作
 * 空态标签使用，保持和原 OutlinedTextField 相同的“空着时看到提示”的行为。
 */
@Composable
fun JmTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "",
    placeholder: String? = null,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    textStyle: TextStyle = NexioTheme.textStyles.main,
) {
    val hasLabel = label.isNotBlank()
    NexioTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = if (hasLabel) label else placeholder.orEmpty(),
        useLabelAsPlaceholder = !hasLabel && !placeholder.isNullOrBlank(),
        enabled = enabled,
        readOnly = readOnly,
        textStyle = textStyle,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        singleLine = singleLine,
        maxLines = maxLines,
    )
}
