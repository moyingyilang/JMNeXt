package com.jmnext.desktop

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.haooz.nexioui.switch.Switch as NexioSwitch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jmnext.data.JmRepository
import com.jmnext.data.home.HomeConfig
import com.jmnext.data.home.HomeSectionConfig
import com.jmnext.data.remote.JmJson
import com.jmnext.data.remote.dto.ListItem
import com.jmnext.desktop.i18n.tl
import com.jmnext.desktop.i18n.tlf
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.util.UUID

/**
 * 首页配置的桌面端持久化（2.6.3）。
 *
 * 键名与 Android 的 AppPrefs 一致（`home_config`），序列化格式也相同，
 * 这样同一份配置在两端之间可读；桌面端没有 Bento，showBento 仍原样保留。
 */
class HomeConfigStore(
    private val prefs: PreferencesKeyValueStore = PreferencesKeyValueStore("jm_prefs"),
) {
    fun load(): HomeConfig = runCatching {
        JmJson.decodeFromString(
            HomeConfig.serializer(),
            prefs.getString(KEY_HOME_CONFIG, null) ?: "{}",
        )
    }.getOrDefault(HomeConfig())

    fun save(config: HomeConfig) {
        prefs.putString(KEY_HOME_CONFIG, JmJson.encodeToString(HomeConfig.serializer(), config))
    }

    companion object {
        private const val KEY_HOME_CONFIG = "home_config"
    }
}

private data class DesktopCustomSectionResult(
    val items: List<ListItem> = emptyList(),
    val error: String? = null,
)

/**
 * 用户自定义的首页栏目（桌面端，2.6.3 同步 Android）。
 *
 * 只保存查询条件；每个栏目用现有搜索 / 追更接口重新取，不新增服务端协议。
 * 标签级屏蔽照样生效：命中的 id 从这一栏里滤掉。
 */
@Composable
fun CustomHomeSections(
    config: HomeConfig,
    repository: JmRepository,
    refreshTick: Int,
    onOpenComic: (ListItem) -> Unit,
) {
    if (config.sections.isEmpty()) return
    val hiddenIds = rememberHiddenTagIds()

    val results by produceState<Map<String, DesktopCustomSectionResult>>(
        initialValue = emptyMap(),
        config.sections,
        refreshTick,
    ) {
        runCatching { repository.bootstrap() }
        value = coroutineScope {
            config.sections.map { section ->
                async {
                    val sectionResult = runCatching {
                        when (section.kind) {
                            HomeSectionConfig.KIND_TRACKING -> repository.trackingList(page = 1).items
                            else -> {
                                val q = section.query.trim()
                                if (q.isEmpty()) emptyList()
                                else repository.search(
                                    query = q,
                                    page = 1,
                                    order = section.order.takeIf { it.isNotEmpty() },
                                    type = section.searchType.takeIf { it.isNotEmpty() },
                                ).page.items
                            }
                        }
                    }
                    section.id to DesktopCustomSectionResult(
                        items = sectionResult.getOrDefault(emptyList()).take(12),
                        error = sectionResult.exceptionOrNull()?.message,
                    )
                }
            }.awaitAll().toMap()
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xl)) {
        config.sections.forEach { section ->
            val result = results[section.id]
            val visible = result?.items.orEmpty().filterNot { it.id in hiddenIds }
            if (visible.isNotEmpty() || result?.error != null) {
                key(section.id) {
                    Column(Modifier.fillMaxWidth()) {
                        SectionTitle(
                            text = tl(section.title.ifBlank { section.query.ifBlank { section.kind } }),
                            modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 8.dp),
                        )
                        if (result?.error != null) {
                            Text(
                                text = tlf("加载失败：%1\$s", result.error),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(vertical = Spacing.xs),
                            )
                        }
                        if (visible.isNotEmpty()) {
                            LaunchedEffect(visible.map { it.id }) {
                                visible.forEach { TagBlocker.request(it.id) }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                                verticalAlignment = Alignment.Top,
                            ) {
                                visible.forEach { item ->
                                    Box(Modifier.width(140.dp)) {
                                        ComicCover(repository, item) { onOpenComic(item) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 首页栏目编辑（桌面端，2.6.3 同步 Android）。
 *
 * 与 Android 的 HomeSectionsDialog 保存同一份 HomeConfig：
 * 可增删/排序自定义栏目、编辑查询条件、开关内置的推荐分区与最新上架。
 * 桌面端没有 Bento，因此不显示那一项开关。
 */
@Composable
fun HomeSectionsDialog(
    initial: HomeConfig,
    onChange: (HomeConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    var config by remember { mutableStateOf(initial) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var typeKey by remember { mutableStateOf("site") }
    var order by remember { mutableStateOf("") }

    fun resetForm() {
        editingId = null
        title = ""
        query = ""
        typeKey = "site"
        order = ""
    }

    fun update(next: HomeConfig) {
        config = next
        onChange(next)
    }

    fun startEdit(section: HomeSectionConfig) {
        editingId = section.id
        title = section.title
        query = section.query
        typeKey = if (section.kind == HomeSectionConfig.KIND_TRACKING) {
            HomeSectionConfig.KIND_TRACKING
        } else {
            section.searchType
        }
        order = section.order
    }

    fun save() {
        val cleanTitle = title.trim()
        val isTracking = typeKey == HomeSectionConfig.KIND_TRACKING
        val cleanQuery = query.trim()
        if (cleanTitle.isEmpty() || (!isTracking && cleanQuery.isEmpty())) return
        val section = HomeSectionConfig(
            id = editingId ?: UUID.randomUUID().toString(),
            title = cleanTitle,
            kind = if (isTracking) HomeSectionConfig.KIND_TRACKING else HomeSectionConfig.KIND_SEARCH,
            query = if (isTracking) "" else cleanQuery,
            searchType = if (isTracking) "site" else typeKey,
            order = if (isTracking) "" else order,
        )
        val sections = config.sections.toMutableList()
        val oldIndex = sections.indexOfFirst { it.id == section.id }
        if (oldIndex >= 0) sections[oldIndex] = section else sections += section
        update(config.copy(sections = sections))
        resetForm()
    }

    val typeOptions = SEARCH_TYPES.map { it.first to tl(it.second) } +
        (HomeSectionConfig.KIND_TRACKING to tl("追更"))
    val orderOptions = SEARCH_ORDERS.map { it.first to tl(it.second) }
    val isTracking = typeKey == HomeSectionConfig.KIND_TRACKING

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tl("编辑主页栏目")) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            ) {
                ToggleRow(
                    label = tl("显示推荐分区"),
                    checked = config.showRecommend,
                    onChange = { update(config.copy(showRecommend = it)) },
                )
                ToggleRow(
                    label = tl("显示最新上架"),
                    checked = config.showLatest,
                    onChange = { update(config.copy(showLatest = it)) },
                )
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    text = tl("主页栏目"),
                    style = MaterialTheme.typography.titleSmall,
                )
                if (config.sections.isEmpty()) {
                    Text(
                        text = tl("还没有自定义栏目"),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(vertical = Spacing.sm),
                    )
                }
                config.sections.forEachIndexed { index, section ->
                    Column(Modifier.fillMaxWidth().padding(vertical = Spacing.xs)) {
                        Text(section.title, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = if (section.kind == HomeSectionConfig.KIND_TRACKING) {
                                tl("追更")
                            } else {
                                section.query
                            },
                            style = MaterialTheme.typography.labelSmall,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            TextButton(onClick = { startEdit(section) }) {
                                Text(tl("编辑"))
                            }
                            TextButton(
                                enabled = index > 0,
                                onClick = {
                                    val sections = config.sections.toMutableList()
                                    val prev = sections[index - 1]
                                    sections[index - 1] = section
                                    sections[index] = prev
                                    update(config.copy(sections = sections))
                                },
                            ) {
                                Text(tl("上移"))
                            }
                            TextButton(
                                enabled = index < config.sections.lastIndex,
                                onClick = {
                                    val sections = config.sections.toMutableList()
                                    val next = sections[index + 1]
                                    sections[index + 1] = section
                                    sections[index] = next
                                    update(config.copy(sections = sections))
                                },
                            ) {
                                Text(tl("下移"))
                            }
                            TextButton(
                                onClick = {
                                    update(config.copy(sections = config.sections.filterNot { it.id == section.id }))
                                    if (editingId == section.id) resetForm()
                                },
                            ) {
                                Text(tl("删除"))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(Spacing.md))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(tl("栏目标题")) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                if (!isTracking) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text(tl("关键词")) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                }
                ExpandableOptionRow(
                    title = tl("类型"),
                    options = typeOptions,
                    selected = typeKey,
                    onSelect = { typeKey = it },
                    modifier = Modifier.padding(top = Spacing.sm),
                )
                if (!isTracking) {
                    ExpandableOptionRow(
                        title = tl("排序"),
                        options = orderOptions,
                        selected = order,
                        onSelect = { order = it },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        enabled = title.isNotBlank() && (isTracking || query.isNotBlank()),
                        onClick = { save() },
                    ) {
                        Text(tl(if (editingId == null) "添加栏目" else "保存"))
                    }
                    if (editingId != null) {
                        TextButton(onClick = { resetForm() }) {
                            Text(tl("取消编辑"))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(tl("完成"))
            }
        },
    )
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.weight(1f))
        NexioSwitch(checked = checked, onCheckedChange = onChange)
    }
}
