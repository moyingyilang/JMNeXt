package com.jmnext.desktop

import com.jmnext.desktop.i18n.I18n
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jmnext.data.JmRepository
import com.jmnext.data.prefs.HistoryEntry
import com.jmnext.data.prefs.HistoryStore
import com.jmnext.data.prefs.LOCAL_NAMESPACE
import com.jmnext.data.remote.dto.ListItem
import com.jmnext.desktop.i18n.tl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 历史（桌面端，1.9.x，整文件重写）。
 *
 * **为什么重写**：旧实现与追更共用一个 AccountListPage，而那个页面顶部的状态行用了
 * `Row(Modifier.fillMaxSize())` —— 它占满整个高度，导致下面的列表拿到零高度：
 * 数据到了、计数对、一个封面都不画（用户报的"列表空但显示已加载 N 条"）。
 * 补丁改成 fillMaxWidth 能治，但那一页还混着两个页面的需求；用户明确要求重写，
 * 于是这里独立成文件，布局一次写对。
 *
 * **布局约定（三个列表页统一）**：
 *   顶层 Column(fillMaxSize)
 *     ├─ 顶部条 Row(fillMaxWidth)      ← 只能用 fillMaxWidth
 *     └─ 列表 LazyVerticalGrid(weight(1f))  ← 占满剩余高度，不能用 fillMaxSize
 * 这条约定是为了避免"列表零高度"这类只有跑起来才看得见的错误。
 *
 * 删除单条历史是写操作（deleteHistory），只在用户点击时调用；开发期间我没点过它，
 * 所以该路径未经我验证。
 */
@Composable
fun HistoryScreen(repository: JmRepository, onOpenComic: (ListItem) -> Unit) {
    val loggedIn = repository.auth.isLoggedIn
    val scope = rememberCoroutineScope()
    // 本地历史库（与 Android 共用同一份 HistoryStore 与命名空间约定）
    val localStore = remember { HistoryStore(PreferencesKeyValueStore("jm_history")) }

    var items by remember { mutableStateOf<List<ListItem>>(emptyList()) }
    var total by remember { mutableStateOf(0) }
    var page by remember { mutableStateOf(1) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("加载中…") }
    var notice by remember { mutableStateOf<String?>(null) }
    /** 每条来源：local / account，界面据此标注（与 Android 一致）。 */
    var sources by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    fun load(next: Int) {
        busy = true
        scope.launch {
            // 2.3.4.0：与 Android 同步——首次加载把服务端历史**全量**拉回来，只补本地没有的，
            // 用"比本地最小时间还早、按服务端顺序递增"的合成时间沉到列表底部。
            if (next == 1 && loggedIn) {
                runCatching {
                    val existing = localStore.all(LOCAL_NAMESPACE)
                    val known = existing.mapTo(HashSet()) { it.aid }
                    val fresh = ArrayList<HistoryEntry>()
                    var p = 1
                    var lastFirst: String? = null
                    while (p <= 2000) {
                        val payload = repository.history(page = p).let { it }
                        if (payload.list.isEmpty()) break
                        val firstId = payload.list.first().id
                        if (firstId == lastFirst) break
                        lastFirst = firstId
                        payload.list.forEach { item ->
                            if (item.id !in known) {
                                fresh += HistoryEntry(
                                    aid = item.id,
                                    title = item.name.orEmpty(),
                                    cover = item.image,
                                    source = "account",
                                )
                            }
                        }
                        if (payload.list.size < 20) break
                        p++
                    }
                    if (fresh.isNotEmpty()) {
                        val now = System.currentTimeMillis()
                        val base = (existing.minOfOrNull { it.updatedAt } ?: now).coerceAtMost(now) - 1
                        localStore.mergeImported(
                            LOCAL_NAMESPACE,
                            fresh.mapIndexed { i, e -> e.copy(updatedAt = base - i) },
                        )
                    }
                }
            }

            // 本地优先：未登录也能看；登录后与服务端并集，同 id 保留本地那条。
            val localEntries = runCatching { localStore.all(LOCAL_NAMESPACE) }.getOrDefault(emptyList())
            val localItems = localEntries.map { entry ->
                ListItem(
                    id = entry.aid,
                    name = entry.title.ifBlank { entry.aid },
                    image = entry.cover,
                )
            }
            val srcMap = localEntries.associate { it.aid to "local" }.toMutableMap()

            var remoteTotal = 0
            val remoteItems = if (loggedIn) {
                runCatching { repository.history(page = next) }
                    .onSuccess { payload ->
                        remoteTotal = payload.totalCount
                        payload.list.forEach { srcMap.putIfAbsent(it.id, "account") }
                    }
                    .getOrNull()?.list.orEmpty()
            } else {
                emptyList()
            }

            val merged = if (next == 1) {
                localItems + remoteItems.filterNot { r -> localItems.any { it.id == r.id } }
            } else {
                items + remoteItems.filterNot { r -> items.any { it.id == r.id } }
            }
            items = merged
            sources = srcMap
            total = if (remoteTotal > 0) maxOf(remoteTotal, merged.size) else merged.size
            page = next
            val localCount = srcMap.count { it.value == "local" }
            status = when {
                merged.isEmpty() -> if (loggedIn) "还没有观看记录" else "还没有观看记录（本地为空）"
                localCount > 0 -> I18n.trf("已加载 %1\$d 条（其中本地 %2\$d 条）", merged.size, localCount)
                else -> I18n.trf("已加载 %1\$d 条 / 共 %2\$d 条", merged.size, total)
            }
            Log.line("历史", status)
            busy = false
        }.invokeOnCompletion { busy = false }
    }

    LaunchedEffect(loggedIn) { load(1) }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(
                tl("历史"),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = LocalJmSpec.current.type.titleWeight,
                ),
            )
        if (items.isNotEmpty() || busy) StatusLine(status, busy)
            if (items.isNotEmpty() && items.size < total) {
                Button(enabled = !busy, onClick = { load(page + 1) }) { Text(tl("加载更多")) }
            }
            notice?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }

        if (items.isEmpty()) {
            MessageState(
                title = status,
                modifier = Modifier.fillMaxWidth().weight(1f),
                onRetry = { load(1) },
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(168.dp),
                contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.lg),
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) {
                items(items, key = { it.id }) { item ->
                    Column {
                        ComicCover(repository, item, modifier = Modifier.animateItem()) { onOpenComic(item) }
                        if (sources[item.id] == "local") {
                            Text(
                                tl("本地"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        TextButton(
                            onClick = {
                                busy = true
                                notice = null
                                scope.launch {
                                    runCatching { repository.deleteHistory(item.id) }
                                        .onSuccess {
                                            items = items.filterNot { it.id == item.id }
                                            total = (total - 1).coerceAtLeast(0)
                                            Log.line("历史", "已删除一条：" + (item.name ?: item.id))
                                        }
                                        .onFailure {
                                            if (it is CancellationException) return@onFailure
                                            // 失败必须说出来：否则表现只是"那一行又回来了"，没有解释
                                            notice = I18n.trf("删除失败：%1\$s", it.message)
                                            Log.error("历史", "删除失败（列表未变）", it)
                                        }
                                    busy = false
                                }
                            },
                        ) { Text(tl("删除"), style = MaterialTheme.typography.labelSmall) }
                    }
                }
            }
            }
    }
}
