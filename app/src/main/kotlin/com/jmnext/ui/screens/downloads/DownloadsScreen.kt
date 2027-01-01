package com.jmnext.ui.screens.downloads

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.jmnext.icons.filled.FolderOpen
import com.jmnext.icons.filled.OpenInNew
import com.jmnext.icons.filled.SettingsBackupRestore
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jmnext.data.download.BuiltInDownloader
import com.jmnext.ui.components.GlassLevel
import com.jmnext.ui.components.GlassSurface
import com.jmnext.ui.components.GlassTopBar
import com.jmnext.ui.theme.JmTheme
import com.jmnext.ui.theme.Spacing
import com.jmnext.ui.components.JmIconButton
import com.jmnext.ui.components.JmTextButton

/**
 * 下载页（2.4.0）。底栏一级入口。
 *
 * 列表是**平铺**的（无圆角背景层）：它占满整屏、前面是 Tab，圆角容器会显得像悬浮卡片；
 * 只需要行分隔线来读行。
 */
@Composable
fun DownloadsScreen(
    downloader: BuiltInDownloader,
    onBack: (() -> Unit)? = null,
) {
    val tasks by downloader.tasks.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val c = JmTheme.colors

    Column(Modifier.fillMaxSize()) {
        GlassTopBar(
            title = "下载",
            subtitle = if (tasks.isEmpty()) null else {
                "${tasks.count { it.state == BuiltInDownloader.State.Done }}/${tasks.size} 完成"
            },
            navigation = onBack?.let { back ->
                {
                    JmIconButton(onClick = back) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = c.accent)
                    }
                }
            },
            actions = {
                if (tasks.any { it.state == BuiltInDownloader.State.Done || it.state == BuiltInDownloader.State.Failed }) {
                    JmTextButton(onClick = { downloader.clearFinished() }) {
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
            // 平铺：不画圆角容器，只保留行与分隔线
            Column(Modifier.fillMaxSize().padding(horizontal = Spacing.md)) {
                LazyColumn(contentPadding = PaddingValues(vertical = Spacing.sm)) {
                    items(tasks, key = { it.id }) { task ->
                        DownloadRow(
                            task = task,
                            context = context,
                            downloader = downloader,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadRow(
    task: BuiltInDownloader.Task,
    context: Context,
    downloader: BuiltInDownloader,
) {
    val c = JmTheme.colors
    Column(Modifier.fillMaxWidth().heightIn(min = 88.dp).padding(vertical = Spacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                // 标题两行，再多才省略（整部作品名常常很长）
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = c.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when (task.state) {
                        BuiltInDownloader.State.Queued -> "排队中"
                        BuiltInDownloader.State.Running -> "下载中 ${(task.progress * 100).toInt()}%"
                        BuiltInDownloader.State.Done -> "已完成"
                        BuiltInDownloader.State.Converting -> "转换中…"
                        BuiltInDownloader.State.Failed -> "失败：${task.error.orEmpty()}"
                        BuiltInDownloader.State.Canceled -> "已取消"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = when (task.state) {
                        BuiltInDownloader.State.Failed -> c.error
                        BuiltInDownloader.State.Running,
                        BuiltInDownloader.State.Converting,
                        BuiltInDownloader.State.Done -> c.accent
                        else -> c.textTertiary
                    },
                )
            }
            when (task.state) {
                BuiltInDownloader.State.Queued,
                BuiltInDownloader.State.Running,
                -> JmTextButton(onClick = { downloader.cancel(task.id) }) { Text("取消") }
                BuiltInDownloader.State.Failed,
                BuiltInDownloader.State.Canceled,
                -> JmTextButton(onClick = { downloader.retry(task.id) }) { Text("重试") }
                BuiltInDownloader.State.Done -> {
                    // 在文件夹中打开
                    JmIconButton(onClick = {
                        val dir = downloader.dir()
                        runCatching {
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.files",
                                dir,
                            )
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, "resource/folder")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(intent)
                        }.onFailure {
                            // 系统没有支持"打开文件夹"的应用时，退到打开文件本身
                            openPath(context, task.path)
                        }
                    }) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = "在文件夹中打开", tint = c.accent)
                    }
                    // 转标准 zip：只对已完成的包显示（转换后显示"打开转换包"）
                    if (task.convertedPath != null) {
                        JmIconButton(onClick = { openPath(context, task.convertedPath) }) {
                            Icon(Icons.Filled.OpenInNew, contentDescription = "打开转换包", tint = c.accent)
                        }
                    } else {
                        JmIconButton(onClick = { downloader.convertToStandardZip(task.id) }) {
                            Icon(Icons.Filled.SettingsBackupRestore, contentDescription = "转标准 zip", tint = c.accent)
                        }
                    }
                }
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

private fun openPath(context: Context, path: String?) {
    val file = path?.let { java.io.File(it) }?.takeIf { it.exists() } ?: return
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/zip")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            },
        )
    }
}
