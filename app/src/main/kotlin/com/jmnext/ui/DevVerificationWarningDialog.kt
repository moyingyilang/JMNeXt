package com.jmnext.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.content.Intent
import android.net.Uri
import com.jmnext.R
import com.jmnext.ui.theme.JmTheme
import com.jmnext.ui.theme.Radius
import com.jmnext.ui.theme.jmShape

/**
 * 开发者认证提示（2026/2027 起 Google 的实名要求）。
 *
 * 用项目自己的配色/圆角，而不是平台默认的 Material 对话框：
 * 它出现在首次启动的欢迎位置，观感必须是「这个应用的一部分」，不能像系统弹窗。
 *
 * 三个出路各给一个按钮：知道了（关掉）、更多信息（keepandroidopen.org）、
 * 了解替代安装方式（同一页面的方案段落）。
 */
@Composable
fun DevVerificationWarningDialog(onDismiss: () -> Unit) {
    val c = JmTheme.colors
    val context = LocalContext.current

    fun open(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = jmShape(Radius.xl),
        containerColor = c.surfaceMica,
        titleContentColor = c.text,
        textContentColor = c.textSecondary,
        title = {
            Text(
                text = stringResource(R.string.dev_verify_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.dev_verify_message),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = c.accent),
            ) {
                Text(stringResource(R.string.dev_verify_ok), fontWeight = FontWeight.Medium)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = {
                        open("https://keepandroidopen.org")
                        onDismiss()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = c.textSecondary),
                ) { Text(stringResource(R.string.dev_verify_more)) }
                TextButton(
                    onClick = {
                        open("https://keepandroidopen.org")
                        onDismiss()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = c.textSecondary),
                ) { Text(stringResource(R.string.dev_verify_local_install)) }
            }
        },
    )
}
