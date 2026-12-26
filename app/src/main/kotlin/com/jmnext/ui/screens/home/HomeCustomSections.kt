package com.jmnext.ui.screens.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import com.jmnext.data.JmRepository
import com.jmnext.data.home.HomeConfig
import com.jmnext.data.home.HomeSectionConfig
import com.jmnext.data.remote.dto.ListItem
import com.jmnext.data.remote.userFacingErrorText
import com.jmnext.ui.ComicTarget
import com.jmnext.ui.LocalTagBlocker
import com.jmnext.ui.components.ComicCard
import com.jmnext.ui.components.SectionTitle
import com.jmnext.ui.rememberComicLongPress
import com.jmnext.ui.theme.JmTheme
import com.jmnext.ui.theme.Spacing

private data class CustomSectionResult(
    val items: List<ListItem> = emptyList(),
    val error: String? = null,
)

/**
 * 用户自定义的首页栏目（2.6.3）。
 *
 * 所有栏目都复用现有接口：search 走搜索，tracking 走追更；不引入新的服务端协议。
 * 屏蔽规则仍然对所有栏目生效，因此把要排除的 tag 配进屏蔽设置即可做"非 H"这类过滤。
 */
@Composable
fun CustomHomeSections(
    config: HomeConfig,
    repo: JmRepository,
    refreshTick: Int,
    onOpenComic: (ComicTarget) -> Unit,
) {
    if (config.sections.isEmpty()) return
    val tagBlocker = LocalTagBlocker.current
    val hiddenFlow = remember(tagBlocker) {
        tagBlocker?.hidden ?: MutableStateFlow(emptySet<String>())
    }
    val hidden by hiddenFlow.collectAsStateWithLifecycle()

    val results by produceState<Map<String, CustomSectionResult>>(
        initialValue = emptyMap(),
        config.sections,
        refreshTick,
    ) {
        runCatching { repo.bootstrap() }
        value = coroutineScope {
            config.sections.map { section ->
                async {
                    val sectionResult = runCatching {
                        when (section.kind) {
                            HomeSectionConfig.KIND_TRACKING -> repo.trackingList(page = 1).items
                            else -> {
                                val q = section.query.trim()
                                if (q.isEmpty()) emptyList()
                                else repo.search(
                                    query = q,
                                    page = 1,
                                    order = section.order.takeIf { it.isNotEmpty() },
                                    type = section.searchType.takeIf { it.isNotEmpty() },
                                ).page.items
                            }
                        }
                    }
                    section.id to CustomSectionResult(
                        items = sectionResult.getOrDefault(emptyList()).take(12),
                        error = sectionResult.exceptionOrNull()?.let { userFacingErrorText(it) },
                    )
                }
            }.awaitAll().toMap()
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xl)) {
        config.sections.forEach { section ->
            val result = results[section.id]
            val visible = result?.items.orEmpty().filterNot { it.id in hidden }
            if (visible.isNotEmpty() || result?.error != null) {
                key(section.id) {
                    Column(Modifier.fillMaxWidth()) {
                        SectionTitle(
                            text = section.title.ifBlank { section.query.ifBlank { section.kind } },
                            modifier = Modifier.padding(horizontal = Spacing.lg),
                        )
                        if (result?.error != null) {
                            Text(
                                text = result.error,
                                style = MaterialTheme.typography.labelSmall,
                                color = JmTheme.colors.error,
                                modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.xs),
                            )
                        }
                        if (visible.isNotEmpty()) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = Spacing.lg),
                                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                            ) {
                                items(visible, key = { it.id }) { comic ->
                                    LaunchedEffect(comic.id) { tagBlocker?.request(comic.id) }
                                    val cover = repo.coverUrl(comic)
                                    ComicCard(
                                        item = comic,
                                        coverUrl = cover,
                                        onClick = {
                                            onOpenComic(ComicTarget(comic.id, cover, comic.name.orEmpty()))
                                        },
                                        onLongClick = rememberComicLongPress(comic),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
