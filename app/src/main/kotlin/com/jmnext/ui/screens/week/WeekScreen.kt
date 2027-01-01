package com.jmnext.ui.screens.week

import androidx.compose.ui.res.stringResource
import com.jmnext.R
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.jmnext.icons.filled.CalendarMonth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.jmnext.ui.ComicTarget
import com.jmnext.ui.jmComicSharedKey
import com.jmnext.data.JmRepository
import com.jmnext.data.remote.dto.ListItem
import com.jmnext.data.remote.dto.WeekCategory
import com.jmnext.data.remote.dto.WeekType
import com.jmnext.ui.LocalRepository
import com.jmnext.ui.components.CardSizes
import com.jmnext.ui.components.ComicCard
import com.jmnext.ui.components.jmAnimateItem
import com.jmnext.ui.components.ErrorBox
import com.jmnext.ui.components.GlassTopBar
import com.jmnext.ui.components.LoadMoreFooter
import com.jmnext.ui.components.LoadingBox
import com.jmnext.ui.components.RequestTagBlock
import com.jmnext.ui.components.rememberHiddenComicIds
import com.jmnext.ui.components.MessageState
import com.jmnext.ui.theme.JmTheme
import com.jmnext.ui.theme.Spacing
import com.jmnext.ui.toUserMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.jmnext.ui.components.JmIconButton

data class WeekUiState(
    val loading: Boolean = true,
    val error: String? = null,
    /** 刊期列表（新→旧）。 */
    val issues: List<WeekCategory> = emptyList(),
    /** 作品类型，取自服务端，客户端不自己编。 */
    val types: List<WeekType> = emptyList(),
    val issue: WeekCategory? = null,
    val type: WeekType? = null,
    val items: List<ListItem> = emptyList(),
    val total: Int = 0,
    val loadingList: Boolean = false,
    val loadingMore: Boolean = false,
    val loadMoreError: String? = null,
    val exhausted: Boolean = false,
)

/**
 * 期刊（周刊）浏览。
 *
 * 服务端的 `week` 接口先给两个「维度」：**刊期**（`categories`，形如「2026第258期09.25 - 09.18」）
 * 与**作品类型**（`type`：日漫 / 其他 / 韩漫），然后 `week/filter` 按这两个 id 取列表。
 * 也就是说这一屏的正确顺序是「先拿维度，再按默认的第一项去筛」，而不是硬编 id ——
 * 实测刊期 id（259）与期号（第 258 期）并不相等，编不出来。
 */
class WeekViewModel(private val repo: JmRepository) : ViewModel() {

    private val _state = MutableStateFlow(WeekUiState())
    val state: StateFlow<WeekUiState> = _state.asStateFlow()

    /** `week/filter` 的页码从 1 起算。 */
    private var page = 1

    /** 换刊期/换类型后自增，用来丢弃过期的「加载更多」结果。 */
    private var generation = 0

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            val result = runCatching {
                repo.bootstrap()
                repo.weekIssues()
            }
            val payload = result.getOrNull()
            val issue = payload?.categories?.firstOrNull()
            val type = payload?.type?.firstOrNull()
            _state.update {
                it.copy(
                    loading = false,
                    issues = payload?.categories.orEmpty(),
                    types = payload?.type.orEmpty(),
                    issue = issue,
                    type = type,
                    error = result.exceptionOrNull().toUserMessage(),
                )
            }
            if (issue != null && type != null) loadList()
        }
    }

    fun selectIssue(next: WeekCategory) {
        if (_state.value.issue?.id == next.id) return
        _state.update { it.copy(issue = next) }
        loadList()
    }

    fun selectType(next: WeekType) {
        if (_state.value.type?.id == next.id) return
        _state.update { it.copy(type = next) }
        loadList()
    }

    fun loadList() {
        val s = _state.value
        val issue = s.issue ?: return
        val type = s.type ?: return
        generation++
        val gen = generation
        page = 1
        _state.update {
            it.copy(
                loadingList = true,
                loadMoreError = null,
                loadingMore = false,
                exhausted = false,
            )
        }
        viewModelScope.launch {
            val result = runCatching { repo.weekList(issue.id, type.id, page = 1) }
            if (gen != generation) return@launch
            _state.update {
                it.copy(
                    loadingList = false,
                    items = result.getOrNull()?.items.orEmpty(),
                    total = result.getOrNull()?.total ?: 0,
                    loadMoreError = if (result.isSuccess) null else result.exceptionOrNull().toUserMessage(),
                )
            }
        }
    }

    fun loadMore() {
        val s = _state.value
        val issue = s.issue ?: return
        val type = s.type ?: return
        if (s.loadingList || s.loadingMore || s.items.isEmpty()) return
        if (s.exhausted || s.loadMoreError != null) return
        if (s.total > 0 && s.items.size >= s.total) {
            _state.update { it.copy(exhausted = true) }
            return
        }

        val gen = generation
        _state.update { it.copy(loadingMore = true, loadMoreError = null) }
        viewModelScope.launch {
            val next = page + 1
            val result = runCatching { repo.weekList(issue.id, type.id, page = next) }
            // 换过刊期/类型：这一页属于上一个条件，丢弃；标记照例落下
            if (gen != generation) {
                _state.update { it.copy(loadingMore = false) }
                return@launch
            }
            _state.update { prev ->
                val more = result.getOrNull()?.items.orEmpty()
                if (result.isSuccess && more.isNotEmpty()) page = next
                prev.copy(
                    loadingMore = false,
                    items = if (result.isSuccess) prev.items + more else prev.items,
                    total = result.getOrNull()?.total?.takeIf { t -> t > 0 } ?: prev.total,
                    loadMoreError = if (result.isSuccess) null else result.exceptionOrNull().toUserMessage(),
                    exhausted = result.isSuccess && more.isEmpty(),
                )
            }
        }
    }

    fun retryLoadMore() {
        _state.update { it.copy(loadMoreError = null) }
        loadMore()
    }
}

/**
 * 期刊浏览页。
 *
 * 官方把入口放在顶栏的日历图标与首页的横幅上（`Header.tsx` / `Banner.tsx` → `/week`），
 * 本应用同理：首页顶栏给一个日历按钮。
 */
@Composable
fun WeekScreen(
    onBack: () -> Unit,
    onOpenComic: (ComicTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val repo = LocalRepository.current
    val vm: WeekViewModel = viewModel(
        factory = viewModelFactory { initializer { WeekViewModel(repo) } },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    // 标签屏蔽（2.3.3）：周刊列表与别处同一套规则
    val hiddenIds = rememberHiddenComicIds()
    val c = JmTheme.colors

    Column(modifier = modifier.fillMaxSize()) {
        GlassTopBar(
            title = stringResource(R.string.week_title),
            subtitle = state.issue?.let { issue ->
                if (state.total > 0) stringResource(R.string.week_issue_fmt, issue.label, state.total) else issue.label
            },
            navigation = {
                JmIconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.week_back),
                        tint = c.accent,
                    )
                }
            },
        )

        // 2.4.0：期刊与类型两行 chip 收成一条筛选栏
        if (state.issues.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.lg, vertical = Spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                com.jmnext.ui.components.JmFilterPill(
                    label = state.issue?.label ?: stringResource(R.string.week_issue_label),
                    options = state.issues.map { it.id to it.label },
                    selected = state.issue?.id.orEmpty(),
                    onSelect = { id -> vm.selectIssue(state.issues.first { it.id == id }) },
                )
                if (state.types.isNotEmpty()) {
                    com.jmnext.ui.components.JmFilterPill(
                        label = state.type?.label ?: stringResource(R.string.week_type_label),
                        options = state.types.map { it.id to it.label },
                        selected = state.type?.id.orEmpty(),
                        onSelect = { id -> vm.selectType(state.types.first { it.id == id }) },
                    )
                }
            }
        }

        when {
            state.loading -> LoadingBox()

            state.error != null && state.issues.isEmpty() ->
                ErrorBox(message = state.error.orEmpty(), onRetry = { vm.load() })

            state.loadingList -> LoadingBox()

            state.items.isEmpty() -> MessageState(
                title = stringResource(R.string.week_empty_title),
                description = stringResource(R.string.week_empty_desc),
                icon = Icons.Filled.CalendarMonth,
                onRetry = { vm.loadList() },
            )

            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = CardSizes.grid),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(Spacing.lg),
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                items(state.items.filterNot { it.id in hiddenIds }, key = { it.id }) { comic ->
                    RequestTagBlock(comic.id)
                    val cover = repo.coverUrl(comic)
                    ComicCard(
                        item = comic,
                        coverUrl = cover,
                        modifier = Modifier.jmAnimateItem(this),
                        // 封面与标题随路由带给详情页：共享元素的第一帧目标矩形
                        onClick = { onOpenComic(ComicTarget(comic.id, cover, comic.name.orEmpty())) },
                        onLongClick = com.jmnext.ui.rememberComicLongPress(comic),
                        sharedKey = jmComicSharedKey(comic.id),
                        width = CardSizes.grid,
                    )
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    LoadMoreFooter(
                        loading = state.loadingMore,
                        error = state.loadMoreError,
                        exhausted = state.exhausted,
                        onLoadMore = { vm.loadMore() },
                        onRetry = { vm.retryLoadMore() },
                    )
                }
            }
        }
    }
}

/** 一行可横向滚动的选择条（刊期有几十项，必须能滚）。 */
@Composable
private fun <T> ChipRow(
    label: String,
    options: List<T>,
    selectedId: String,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.xs)) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = Spacing.lg),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            item {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = JmTheme.colors.textTertiary,
                    modifier = Modifier.padding(end = Spacing.sm),
                )
            }
            items(options) { option ->
                val id = when (option) {
                    is WeekCategory -> option.id
                    is WeekType -> option.id
                    else -> labelOf(option)
                }
                FilterChip(
                    selected = selectedId == id,
                    onClick = { onSelect(option) },
                    label = {
                        Text(labelOf(option), style = MaterialTheme.typography.labelSmall)
                    },
                )
            }
        }
    }
}
