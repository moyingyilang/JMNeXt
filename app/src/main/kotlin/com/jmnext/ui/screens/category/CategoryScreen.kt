package com.jmnext.ui.screens.category

import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import com.jmnext.R
import com.jmnext.ui.components.jmAnimateItem
import com.jmnext.ui.LocalTagBlocker
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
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
import com.jmnext.ui.LocalBottomBarInset
import com.jmnext.data.JmRepository
import com.jmnext.data.remote.dto.CategoryNode
import com.jmnext.data.remote.dto.ListItem
import com.jmnext.data.remote.dto.SubCategory
import com.jmnext.ui.LocalRepository
import com.jmnext.ui.components.CardSizes
import com.jmnext.ui.components.ComicCard
import com.jmnext.ui.components.ErrorBox
import com.jmnext.ui.components.GlassLevel
import com.jmnext.ui.components.GlassSurface
import com.jmnext.ui.components.GlassTopBar
import com.jmnext.ui.components.LoadMoreFooter
import com.jmnext.ui.components.LoadingBox
import com.jmnext.ui.components.MessageState
import com.jmnext.ui.theme.jmShape
import com.jmnext.ui.theme.JmTheme
import com.jmnext.ui.theme.Radius
import com.jmnext.ui.theme.Spacing
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 分类筛选的排序档位。
 *
 * 比搜索多出月榜与周榜 —— 官方 `CatSortData` 里定义了而搜索的 `SearchSortData` 没有，
 * 因此不能复用搜索的枚举。
 */
enum class CategorySort(val key: String, @StringRes val labelRes: Int) {
    LATEST("", com.jmnext.R.string.cat_sort_latest),
    MOST_HEARTS("tf", com.jmnext.R.string.cat_sort_hearts),
    TOTAL_RANK("mv", com.jmnext.R.string.cat_sort_total),
    MONTH_RANK("mv_m", com.jmnext.R.string.cat_sort_month),
    WEEK_RANK("mp_w", com.jmnext.R.string.cat_sort_week),
}

data class CategoryUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val categories: List<CategoryNode> = emptyList(),
    /**
     * 分组标签（`categories` 响应的 `blocks`）。
     *
     * 官方用它做「主题 A 漫 / 角色」这类标签组（`DialogModal.tsx` 里把每组的 `content`
     * 逐个渲染成跳 `/search?filter=<tag>` 的入口），这里放在结果网格下方。
     */
    val blocks: List<com.jmnext.data.remote.dto.CategoryBlock> = emptyList(),
    /** 加载失败时用于兜底的标签（来自 `hot_tags`）。 */
    val fallbackTags: List<String> = emptyList(),
    val parent: CategoryNode? = null,
    val sub: SubCategory? = null,
    val sort: CategorySort = CategorySort.LATEST,
    val loadingList: Boolean = false,
    val listError: String? = null,
    val comics: List<ListItem> = emptyList(),
    val loadingMore: Boolean = false,
    val total: Int = 0,
    /** 续加失败的原因（与 [listError] 分开，见 loadMore）。 */
    val loadMoreError: String? = null,
    /** 已经到底。 */
    val exhausted: Boolean = false,
)

class CategoryViewModel(private val repo: JmRepository) : ViewModel() {

    private val _state = MutableStateFlow(CategoryUiState())
    val state: StateFlow<CategoryUiState> = _state.asStateFlow()

    private var page = 1

    /** 每次换分类/子类/排序后重新加载时自增，用于丢弃过期的「加载更多」结果。 */
    private var generation = 0

    init {
        loadTree()
    }

    /** 拉分类树；失败则退回热门标签，保证这一屏不会是死的。 */
    fun loadTree() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            runCatching { repo.bootstrap() }
            val tree = runCatching { repo.categories() }
            val tags = if (tree.isFailure) runCatching { repo.hotTags() }.getOrDefault(emptyList()) else emptyList()

            val first = tree.getOrNull()?.categories?.firstOrNull()
            _state.update {
                it.copy(
                    loading = false,
                    error = tree.exceptionOrNull()?.message,
                    categories = tree.getOrNull()?.categories.orEmpty(),
                    blocks = tree.getOrNull()?.blocks.orEmpty(),
                    fallbackTags = tags,
                    parent = first,
                    sub = null,
                )
            }
            if (first != null) loadList()
        }
    }

    fun selectParent(node: CategoryNode) {
        if (_state.value.parent?.slug == node.slug) return
        // 换父分类时子分类选择必须清掉，否则会带着上一个父的子项去请求
        _state.update { it.copy(parent = node, sub = null) }
        loadList()
    }

    fun selectSub(sub: SubCategory?) {
        _state.update { it.copy(sub = sub) }
        loadList()
    }

    /** 续加失败后的重试：先清错误，否则 [loadMore] 会立刻早退。 */
    fun retryLoadMore() {
        _state.update { it.copy(loadMoreError = null) }
        loadMore()
    }

    fun setSort(sort: CategorySort) {
        if (_state.value.sort == sort) return
        _state.update { it.copy(sort = sort) }
        loadList()
    }

    /**
     * 分类筛选的 `c` 参数：父分类传 slug，子分类传 `<父 slug>_<子 slug>`。
     *
     * 返回**空串是合法状态**（分类树第一项「最新A漫」的 slug 就是空串，语义为「不筛选」），
     * 由仓储层决定省略该参数，这里不能把它当作「没有分类」而拒绝加载。
     */
    private fun filterKey(): String {
        val s = _state.value
        val parent = s.parent ?: return ""
        return s.sub?.let { "${parent.slug}_${it.slug}" } ?: parent.slug
    }

    fun loadList() {
        if (_state.value.parent == null) return
        val key = filterKey()
        generation++
        val gen = generation
        page = 1
        _state.update {
            it.copy(
                loadingList = true,
                listError = null,
                loadMoreError = null,
                loadingMore = false,
                exhausted = false,
            )
        }
        viewModelScope.launch {
            val result = runCatching {
                repo.categoryFilter(key, page = 1, order = _state.value.sort.key)
            }
            if (gen != generation) return@launch
            _state.update {
                it.copy(
                    loadingList = false,
                    comics = result.getOrNull()?.items.orEmpty(),
                    total = result.getOrNull()?.total ?: 0,
                    listError = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    fun loadMore() {
        val s = _state.value
        if (s.parent == null || s.loadingList || s.loadingMore || s.comics.isEmpty()) return
        if (s.exhausted || s.loadMoreError != null) return
        val key = filterKey()
        if (s.total > 0 && s.comics.size >= s.total) {
            _state.update { it.copy(exhausted = true) }
            return
        }

        val gen = generation
        _state.update { it.copy(loadingMore = true, loadMoreError = null) }
        viewModelScope.launch {
            val next = page + 1
            val result = runCatching {
                repo.categoryFilter(key, page = next, order = _state.value.sort.key)
            }
            // 分类/子类/排序已被改过：这一页属于旧条件，丢弃；标记照例落下
            if (gen != generation) {
                _state.update { it.copy(loadingMore = false) }
                return@launch
            }
            _state.update { prev ->
                val more = result.getOrNull()?.items.orEmpty()
                if (result.isSuccess && more.isNotEmpty()) page = next
                prev.copy(
                    loadingMore = false,
                    comics = if (result.isSuccess) prev.comics + more else prev.comics,
                    total = result.getOrNull()?.total ?: prev.total,
                    loadMoreError = if (result.isSuccess) null else result.exceptionOrNull()?.message,
                    exhausted = result.isSuccess && more.isEmpty(),
                )
            }
        }
    }
}

/**
 * 分类浏览。
 *
 * 三层结构：父分类 → 子分类 → 排序，下面是结果网格。
 * 层级取自 `categories` 接口，结果来自 `categories/filter`。
 *
 * 若分类树拿不到，退回「热门标签」网格（点标签跳搜索）—— 这是改造前的行为，
 * 保留它可以让接口异常时这一屏仍然可用，而不是只剩一个错误提示。
 */
@Composable
fun CategoryScreen(
    onOpenTag: (String) -> Unit,
    onOpenComic: (ComicTarget) -> Unit,
    onOpenCreators: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val repo = LocalRepository.current
    val vm: CategoryViewModel = viewModel(
        factory = viewModelFactory { initializer { CategoryViewModel(repo) } },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val c = JmTheme.colors

    Column(modifier = modifier.fillMaxSize()) {
        GlassTopBar(
            title = stringResource(R.string.cat_title),
            subtitle = state.parent?.name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.cat_browse),
        )

        when {
            state.loading -> LoadingBox()

            state.categories.isEmpty() -> TagFallback(
                tags = state.fallbackTags,
                error = state.error,
                onRetry = { vm.loadTree() },
                onOpenTag = onOpenTag,
            )

            else -> {
                val parent = state.parent
                // 2.4.0：三行筛选条收成**一条可横滑的筛选栏**（父分类 / 子分类 / 排序），
                // 每项点开是下拉菜单。原来的三行 chip 把类目页顶掉了三分之一屏。
                CategoryFilterBar(
                    parents = state.categories.map { it.slug to (it.name ?: it.slug) },
                    selectedParent = parent?.slug.orEmpty(),
                    subs = (if (parent?.subCategories.isNullOrEmpty()) emptyList() else {
                        listOf("" to stringResource(R.string.cat_all)) +
                            parent?.subCategories.orEmpty().map { it.slug to (it.name ?: it.slug) }
                    }),
                    selectedSub = state.sub?.slug.orEmpty(),
                    sorts = CategorySort.entries.map { it.key to stringResource(it.labelRes) },
                    selectedSort = state.sort.key,
                    onParent = { slug ->
                        state.categories.find { it.slug == slug }?.let { vm.selectParent(it) }
                    },
                    onSub = { slug ->
                        vm.selectSub(if (slug.isEmpty()) null else parent?.subCategories?.find { it.slug == slug })
                    },
                    onSort = { key ->
                        CategorySort.entries.find { it.key == key }?.let { vm.setSort(it) }
                    },
                )

                val listError = state.listError
                when {
                    state.loadingList -> LoadingBox()

                    listError != null -> ErrorBox(
                        message = listError,
                        onRetry = { vm.loadList() },
                    )

                    state.comics.isEmpty() -> MessageState(
                        title = stringResource(R.string.cat_empty),
                        icon = Icons.Filled.Sell,
                        onRetry = { vm.loadList() },
                    )

                    else -> CategoryGrid(
                        comics = state.comics,
                        repo = repo,
                        blocks = state.blocks,
                        loadingMore = state.loadingMore,
                        loadMoreError = state.loadMoreError,
                        exhausted = state.exhausted,
                        onOpenComic = onOpenComic,
                        onOpenTag = onOpenTag,
                        onLoadMore = { vm.loadMore() },
                        onRetryLoadMore = { vm.retryLoadMore() },
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryChipRow(
    label: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    val c = JmTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = c.textTertiary,
            modifier = Modifier.padding(start = Spacing.lg, end = Spacing.sm),
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            items(options) { (key, text) ->
                FilterChip(
                    selected = selected == key,
                    onClick = { if (selected != key) onSelect(key) },
                    label = { Text(text, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }
    }
}

/**
 * 结果网格。
 *
 * 触底加载用一个铺满整行的页脚项实现 —— LazyVerticalGrid 只组合可见项，
 * 因此「页脚可见」等价于「已滑到底」，不需要额外监听滚动位置。
 */
/**
 * 分类页的一条筛选栏（2.4.0）。
 *
 * 父分类 / 子分类 / 排序各是一颗胶囊，点开在下拉菜单里选。
 * 之前是「三行 chip，每行一个标签 + 横向滚动」，占了整屏三分之一还读不出层级。
 */
@Composable
private fun CategoryFilterBar(
    parents: List<Pair<String, String>>,
    selectedParent: String,
    subs: List<Pair<String, String>>,
    selectedSub: String,
    sorts: List<Pair<String, String>>,
    selectedSort: String,
    onParent: (String) -> Unit,
    onSub: (String) -> Unit,
    onSort: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Spacing.lg, vertical = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterPill(
            label = parents.firstOrNull { it.first == selectedParent }?.second
                ?: stringResource(R.string.cat_label),
            options = parents,
            selected = selectedParent,
            onSelect = onParent,
        )
        if (subs.isNotEmpty()) {
            FilterPill(
                label = subs.firstOrNull { it.first == selectedSub }?.second
                    ?: stringResource(R.string.cat_sub_label),
                options = subs,
                selected = selectedSub,
                onSelect = onSub,
            )
        }
        FilterPill(
            label = sorts.firstOrNull { it.first == selectedSort }?.second
                ?: stringResource(R.string.cat_sort),
            options = sorts,
            selected = selectedSort,
            onSelect = onSort,
        )
    }
}

@Composable
private fun FilterPill(
    label: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    val c = JmTheme.colors
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(Radius.pill))
                .background(c.surface2)
                .clickable { expanded = true }
                .padding(horizontal = Spacing.md, vertical = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.xxs),
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = c.text)
            Icon(
                imageVector = Icons.Filled.ExpandMore,
                contentDescription = null,
                tint = c.textTertiary,
                modifier = Modifier.size(16.dp),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (key, text) ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text,
                            color = if (key == selected) c.accent else c.text,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(key)
                    },
                )
            }
        }
    }
}

@Composable
private fun CategoryGrid(
    comics: List<ListItem>,
    repo: JmRepository,
    blocks: List<com.jmnext.data.remote.dto.CategoryBlock>,
    loadingMore: Boolean,
    loadMoreError: String?,
    exhausted: Boolean,
    onOpenComic: (ComicTarget) -> Unit,
    onOpenTag: (String) -> Unit,
    onLoadMore: () -> Unit,
    onRetryLoadMore: () -> Unit,
) {
    val gridState = rememberLazyGridState()
    val atBottom by remember {
        derivedStateOf {
            val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= gridState.layoutInfo.totalItemsCount - 2
        }
    }
    LaunchedEffect(atBottom, comics.size) {
        if (atBottom && comics.isNotEmpty()) onLoadMore()
    }

    // 标签屏蔽（1.5.1）：列表接口不返回标签，命中集合是**异步**补上来的；
    // 没有解析器（或没有标签规则）时恒为空集合，列表照常显示。
    val tagBlocker = LocalTagBlocker.current
    val hiddenIds by remember(tagBlocker) {
        tagBlocker?.hidden ?: MutableStateFlow(emptySet<String>())
    }.collectAsStateWithLifecycle()
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = CardSizes.grid),
        state = gridState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Spacing.lg,
            end = Spacing.lg,
            top = Spacing.lg,
            // 悬浮底栏压在上面：底部要把它的高度留出来，否则最后一格滚不出来
            bottom = Spacing.lg + LocalBottomBarInset.current,
        ),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        // 命中标签规则的作品滤掉；animateItem() 让被移除后下面的格子平滑上移而不是跳
        items(comics.filterNot { it.id in hiddenIds }, key = { it.id }) { comic ->
            // 条目可见才去取详情拿标签；没有标签规则时 request 内部直接返回，不发任何请求
            LaunchedEffect(comic.id) { tagBlocker?.request(comic.id) }
            val cover = repo.coverUrl(comic)
            ComicCard(
                item = comic,
                coverUrl = cover,
                // 封面与标题随路由带给详情页：共享元素的第一帧目标矩形
                onClick = { onOpenComic(ComicTarget(comic.id, cover, comic.name.orEmpty())) },
                sharedKey = jmComicSharedKey(comic.id),
                modifier = Modifier.jmAnimateItem(this),
                width = CardSizes.grid,
            )
        }

        // 标签组铺满整行放在结果之后：它是「换个方式浏览」的出口，
        // 不该占据结果上方的位置，也不该与结果抢列宽
        if (blocks.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                TagBlocks(blocks = blocks, onOpenTag = onOpenTag)
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            LoadMoreFooter(
                loading = loadingMore,
                error = loadMoreError,
                exhausted = exhausted,
                onLoadMore = onLoadMore,
                onRetry = onRetryLoadMore,
            )
        }
    }
}

/**
 * 分组标签。
 *
 * 用 [FlowRow] 让标签自然换行 —— 标签长度差异很大，固定列数的网格会出现
 * 「长标签被截断、短标签留一大片空白」的问题。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagBlocks(
    blocks: List<com.jmnext.data.remote.dto.CategoryBlock>,
    onOpenTag: (String) -> Unit,
) {
    val c = JmTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        blocks.forEach { block ->
            if (block.content.isEmpty()) return@forEach
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    text = block.title.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    color = c.text,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    block.content.forEach { tag ->
                        Surface(
                            shape = jmShape(Radius.xs),
                            color = c.accentSoft,
                            onClick = { onOpenTag(tag) },
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = c.accent,
                                modifier = Modifier.padding(
                                    horizontal = Spacing.sm,
                                    vertical = Spacing.xs,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 分类树拿不到时的兜底：热门标签网格，点标签跳搜索。 */
@Composable
private fun TagFallback(
    tags: List<String>,
    error: String?,
    onRetry: () -> Unit,
    onOpenTag: (String) -> Unit,
) {
    val c = JmTheme.colors
    when {
        error != null && tags.isEmpty() -> ErrorBox(message = error, onRetry = onRetry)

        tags.isEmpty() -> MessageState(
            title = stringResource(R.string.cat_load_failed),
            icon = Icons.Filled.Sell,
            onRetry = onRetry,
        )

        else -> LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 96.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(Spacing.lg),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            items(tags, key = { it }) { tag ->
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    level = GlassLevel.Card,
                    shape = jmShape(Radius.md),
                    onClick = { onOpenTag(tag) },
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(Spacing.md),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = tag,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.text,
                            maxLines = 2,
                        )
                    }
                }
            }
        }
    }
}
