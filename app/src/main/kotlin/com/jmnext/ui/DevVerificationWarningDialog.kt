package com.jmnext.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jmnext.R
import com.jmnext.ui.theme.JmTheme
import com.jmnext.ui.theme.Radius
import com.jmnext.ui.theme.jmShape
import com.jmnext.ui.components.JmTextButton

/**
 * 开发者认证提示（2026/2027 起 Google 的实名要求）。
 *
 * 故意不用 Material3 的 AlertDialog：它的内容区高度受限，长正文会把按钮挤到卡片外面，
 * 而且默认容器色在深色壁纸上偏透明，正文几乎读不清。这里用 Dialog + 不透明 Surface 自己排版：
 * 标题、正文、三个按钮全部落在同一张卡片里，正文过长时卡片内部滚动。
 *
 * 三个出路：知道了（关掉）、更多信息（keepandroidopen.org）、了解替代安装方式（同页方案段落）。
 */
@Composable
fun DevVerificationWarningDialog(onDismiss: () -> Unit) {
    val c = JmTheme.colors
    // 卡片底色用 MaterialTheme 的 surface：JmTheme 已经把它映射成当前风格/明暗的不透明表面色。
    // 之前用 JmTheme.colors.surface1 在深色壁纸下是偏白的高光层，白字压上去直接看不见。
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current

    fun open(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    Dialog(
        onDismissRequest = onDismiss,
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth(),
            shape = jmShape(Radius.xl),
            color = scheme.surface,
            contentColor = scheme.onSurface,
            shadowElevation = 24.dp,
        ) {
            Column(Modifier.padding(horizontal = 24.dp, vertical = 22.dp)) {
                Text(
                    text = stringResource(R.string.dev_verify_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.dev_verify_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    // 次要出路放左侧，主按钮靠右：读起来是「一个决定 + 两条后路」，而不是
                    // 三颗平级按钮；小屏（384dp）也不会挤成两行。
                    JmTextButton(
                        onClick = {
                            open("https://keepandroidopen.org")
                            onDismiss()
                        },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            horizontal = 0.dp,
                            vertical = 0.dp,
                        ),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = stringResource(R.string.dev_verify_local_install),
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    JmTextButton(
                        onClick = {
                            open("https://keepandroidopen.org")
                            onDismiss()
                        },
                    ) {
                        Text(
                            text = stringResource(R.string.dev_verify_more),
                            style = MaterialTheme.typography.labelLarge,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    JmTextButton(onClick = onDismiss) {
                        Text(
                            text = stringResource(R.string.dev_verify_ok),
                            fontWeight = FontWeight.SemiBold,
                            color = c.accent,
                        )
                    }
                }
            }
        }
    }
}

// speed-probe 1797092704

// speed-probe2 1797092951

// speed-probe3 1797093035

// icons-probe 1797094895
