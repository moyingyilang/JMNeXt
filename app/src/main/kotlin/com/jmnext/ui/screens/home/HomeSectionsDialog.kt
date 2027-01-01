package com.jmnext.ui.screens.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import com.haooz.nexioui.switch.Switch as NexioSwitch
import com.jmnext.ui.components.jmSwitchColors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jmnext.R
import com.jmnext.data.home.HomeConfig
import com.jmnext.data.home.HomeSectionConfig
import com.jmnext.ui.components.ExpandableOptionRow
import com.jmnext.ui.screens.search.SearchFilters
import com.jmnext.ui.theme.Spacing
import java.util.UUID
import com.jmnext.ui.components.JmTextButton
import com.jmnext.ui.components.JmTextField

/**
 * 首页栏目编辑（2.6.3）。
 *
 * 保存的是查询配置而不是结果；自定义栏目和内置区块开关都落在 AppPrefs.homeConfig。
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
    var typeKey by remember { mutableStateOf(SearchFilters.Type.SITE.key) }
    var order by remember { mutableStateOf(SearchFilters.Order.LATEST.key) }

    fun resetForm() {
        editingId = null
        title = ""
        query = ""
        typeKey = SearchFilters.Type.SITE.key
        order = SearchFilters.Order.LATEST.key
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

    val typeOptions = SearchFilters.Type.entries.map { it.key to stringResource(it.labelRes) } +
        (HomeSectionConfig.KIND_TRACKING to stringResource(R.string.home_feed_tracking))
    val orderOptions = SearchFilters.Order.entries.map { it.key to stringResource(it.labelRes) }
    val isTracking = typeKey == HomeSectionConfig.KIND_TRACKING

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.home_sections_edit)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                ToggleRow(
                    label = stringResource(R.string.home_sections_show_bento),
                    checked = config.showBento,
                    onChange = { update(config.copy(showBento = it)) },
                )
                ToggleRow(
                    label = stringResource(R.string.home_sections_show_recommend),
                    checked = config.showRecommend,
                    onChange = { update(config.copy(showRecommend = it)) },
                )
                ToggleRow(
                    label = stringResource(R.string.home_sections_show_latest),
                    checked = config.showLatest,
                    onChange = { update(config.copy(showLatest = it)) },
                )
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    text = stringResource(R.string.home_sections_title),
                    style = MaterialTheme.typography.titleSmall,
                )
                if (config.sections.isEmpty()) {
                    Text(
                        text = stringResource(R.string.home_sections_empty),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(vertical = Spacing.sm),
                    )
                }
                config.sections.forEachIndexed { index, section ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(section.title, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = if (section.kind == HomeSectionConfig.KIND_TRACKING) {
                                    stringResource(R.string.home_feed_tracking)
                                } else {
                                    section.query
                                },
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        JmTextButton(onClick = { startEdit(section) }) {
                            Text(stringResource(R.string.home_sections_edit_action))
                        }
                        JmTextButton(
                            enabled = index > 0,
                            onClick = {
                                val sections = config.sections.toMutableList()
                                val prev = sections[index - 1]
                                sections[index - 1] = section
                                sections[index] = prev
                                update(config.copy(sections = sections))
                            },
                        ) {
                            Text(stringResource(R.string.home_sections_move_up))
                        }
                        JmTextButton(
                            enabled = index < config.sections.lastIndex,
                            onClick = {
                                val sections = config.sections.toMutableList()
                                val next = sections[index + 1]
                                sections[index + 1] = section
                                sections[index] = next
                                update(config.copy(sections = sections))
                            },
                        ) {
                            Text(stringResource(R.string.home_sections_move_down))
                        }
                        JmTextButton(
                            onClick = {
                                update(config.copy(sections = config.sections.filterNot { it.id == section.id }))
                                if (editingId == section.id) resetForm()
                            },
                        ) {
                            Text(stringResource(R.string.home_sections_delete_action))
                        }
                    }
                }
                Spacer(Modifier.height(Spacing.md))
                JmTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = stringResource(R.string.home_sections_title_field),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                if (!isTracking) {
                    JmTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = stringResource(R.string.home_sections_query_field),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                }
                ExpandableOptionRow(
                    title = stringResource(R.string.home_sections_type_field),
                    options = typeOptions,
                    selected = typeKey,
                    onSelect = { typeKey = it },
                    modifier = Modifier.padding(top = Spacing.sm),
                )
                if (!isTracking) {
                    ExpandableOptionRow(
                        title = stringResource(R.string.home_sections_order_field),
                        options = orderOptions,
                        selected = order,
                        onSelect = { order = it },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    JmTextButton(
                        enabled = title.isNotBlank() && (isTracking || query.isNotBlank()),
                        onClick = { save() },
                    ) {
                        Text(
                            stringResource(
                                if (editingId == null) R.string.home_sections_add else R.string.home_sections_save,
                            ),
                        )
                    }
                    if (editingId != null) {
                        JmTextButton(onClick = { resetForm() }) {
                            Text(stringResource(R.string.home_sections_cancel_edit))
                        }
                    }
                }
            }
        },
        confirmButton = {
            JmTextButton(onClick = onDismiss) {
                Text(stringResource(R.string.home_sections_finish))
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
        NexioSwitch(checked = checked, onCheckedChange = onChange, colors = jmSwitchColors())
    }
}
