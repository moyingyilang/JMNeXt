package com.jmnext.ui.components

import androidx.compose.ui.res.stringResource
import com.jmnext.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import com.jmnext.icons.filled.CloudOff
import com.jmnext.icons.filled.Inbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jmnext.ui.theme.JmTheme
import com.jmnext.ui.theme.Spacing
import com.jmnext.ui.LocalUiOptions

/**
 * 加载中。用主题强调色，避免 Material 默认紫在博客配色里显得突兀。
 *
 * 2.3.3 起样式可选（[LoadingAnim]）：圆环（默认）/ 三段弧 / 关闭。
 * 取值走 [LocalUiOptions]，所以设置页一改，所有页面的加载态同时跟着变，
 * 不用在每个调用点各传一次。
 */
@Composable
fun LoadingBox(modifier: Modifier = Modifier) {
    val anim = LocalUiOptions.current.loadingAnim
    // 慢网提示：bootstrap（主机发现 + 登录态）有时要好几秒，期间界面上只有一个转圈，
    // 用户会以为卡死。超过 8 秒补一句说明，至少知道「它还在动」。
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(8_000)
        slow = true
    }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            when (anim) {
                LoadingAnim.Classic -> GifLoading()
                LoadingAnim.Default -> CircularProgressIndicator(
                    color = JmTheme.colors.accent,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(36.dp),
                )
                LoadingAnim.ThreeArc -> ThreeArcLoading(color = JmTheme.colors.accent)
                LoadingAnim.Off -> Unit
            }
            if (slow) {
                Text(
                    text = stringResource(R.string.loading_slow_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = JmTheme.colors.textTertiary,
                    modifier = Modifier.padding(top = Spacing.sm),
                )
            }
        }
    }
}

/**
 * 空态 / 错误态。
 *
 * 刻意做成同一个组件：对用户而言「没内容」和「拿不到内容」的呈现方式基本一致，
 * 差别只在图标、文案与是否给重试按钮。
 */
@Composable
fun MessageState(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    icon: ImageVector = Icons.Filled.Inbox,
    onRetry: (() -> Unit)? = null,
) {
    val c = JmTheme.colors
    Column(
        modifier = modifier.fillMaxSize().padding(Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = c.textTertiary,
            modifier = Modifier.size(40.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = c.text,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Spacing.md),
        )
        if (description != null) {
            Text(
                text = description,
                style = MaterialTheme.typography.bodyLarge,
                color = c.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = Spacing.xs),
            )
        }
        if (onRetry != null) {
            TextButton(onClick = onRetry, modifier = Modifier.padding(top = Spacing.sm)) {
                Text(stringResource(R.string.common_retry), color = c.accent)
            }
        }
    }
}

/** 网络错误态。 */
@Composable
fun ErrorBox(
    message: String,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) = MessageState(
    title = stringResource(R.string.common_load_failed),
    description = message,
    icon = Icons.Filled.CloudOff,
    onRetry = onRetry,
    modifier = modifier,
)
