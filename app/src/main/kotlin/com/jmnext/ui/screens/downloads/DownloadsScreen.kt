package com.jmnext.ui.screens.downloads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jmnext.data.download.BuiltInDownloader
import com.jmnext.ui.components.GlassSurface
import com.jmnext.ui.components.GlassTopBar
import com.jmnext.ui.components.GlassLevel
import com.jmnext.ui.theme.JmTheme
import com.jmnext.ui.theme.Spacing
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack

/**
 * 下载页（2.4.0）。
 *
 * 只列内置下载器的任务：系统下载器的进度在系统通知里，应用拿不到。
 * 行结构沿用分组列表（整块玻璃 + 分隔线），状态用一行说明 + 进度条。
 */
@Composable
fun DownloadsScreen(
    downloader: BuiltInDownloader,
    onBack: (() -> Unit)? = null,
) {
    val tasks by downloader.tasks.collectAsStateWithLifecycle()
    val c = JmTheme.colors

    Column(Modifier.fillMaxSize()) {
        GlassTopBar(
            title = "下载",
            subtitle = if (tasks.isEmpty()) null else "${tasks.count { it.state == BuiltInDownloader.State.Done }}/${tasks.size} 完成",
            navigation = onBack?.let { back ->
                {
                    IconButton(onClick = back) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回",
                            tint = c.accent,
                        )
                    }
                }
            },
            actions = {
                if (tasks.any { it.state == BuiltInDownloader.State.Done || it.state == BuiltInDownloader.State.Failed }) {
                    TextButton(onClick = { downloader.clearFinished() }) {
                        Text("清理已完成", color = c.accent, style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
        )

        if (tasks.isEmpty()) {
            com.jmnext.ui.components.MessageState(
                title = "还没有下载任务",
                description = "在详情页点「下载」后，内置下载器会在这里排队。",
            )
        } else {
            GlassSurface(modifier = Modifier.fillMaxSize(), level = GlassLevel.Card) {
                LazyColumn(contentPadding = PaddingValues(horizontal = Spacing.md, vertical = Spacing.sm)) {
                    items(tasks, key = { it.id }) { task ->
                        Column(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 76.dp).padding(vertical = Spacing.sm),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = c.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = when (task.state) {
                                            BuiltInDownloader.State.Queued -> "排队中"
                                            BuiltInDownloader.State.Running -> {
                                                val pct = (task.progress * 100).toInt()
                                                "下载中 $pct%"
                                            }
                                            BuiltInDownloader.State.Done -> "已完成"
                                            BuiltInDownloader.State.Failed -> "失败：${task.error.orEmpty()}"
                                            BuiltInDownloader.State.Canceled -> "已取消"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (task.state == BuiltInDownloader.State.Failed) c.accent else c.textTertiary,
                                    )
                                }
                                when (task.state) {
                                    BuiltInDownloader.State.Queued,
                                    BuiltInDownloader.State.Running,
                                    -> TextButton(onClick = { downloader.cancel(task.id) }) { Text("取消") }
                                    BuiltInDownloader.State.Failed,
                                    BuiltInDownloader.State.Canceled,
                                    -> TextButton(onClick = { downloader.retry(task.id) }) { Text("重试") }
                                    else -> Unit
                                }
                            }
                            if (task.state == BuiltInDownloader.State.Running) {
                                LinearProgressIndicator(
                                    progress = { task.progress },
                                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.xs),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
