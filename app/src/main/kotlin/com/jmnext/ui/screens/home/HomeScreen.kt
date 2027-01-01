package com.jmnext.ui.screens.home
import com.jmnext.R
import androidx.compose.ui.res.stringResource

import com.jmnext.ui.components.SectionTitle
import com.jmnext.ui.components.jmAnimateItem
import com.jmnext.ui.components.jmEnterStagger
import com.jmnext.data.remote.dto.NotificationItem
import androidx.compose.runtime.produceState
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.ui.platform.LocalContext
import com.jmnext.ui.LocalTagBlocker
import kotlinx.coroutines.flow.MutableStateFlow
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import com.jmnext.icons.filled.CalendarMonth
import com.jmnext.icons.filled.DarkMode
import com.jmnext.icons.filled.LightMode
import com.jmnext.icons.filled.GridView
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.pow
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.jmnext.ui.ComicTarget
import com.jmnext.ui.jmComicSharedKey
import com.jmnext.ui.LocalBottomBarInset
import com.jmnext.data.JmRepository
import com.jmnext.data.home.HomeConfig
import com.jmnext.data.prefs.AppPrefs
import com.jmnext.data.prefs.SharedPrefsKeyValueStore
import com.jmnext.data.remote.dto.PromoteSection
import com.jmnext.ui.LocalRepository
import com.jmnext.ui.components.ComicCard
import com.jmnext.ui.components.ComicRow
import com.jmnext.ui.components.ErrorBox
import com.jmnext.ui.components.GlassTopBar
import com.jmnext.ui.components.topBarTitleStyle
import com.jmnext.ui.components.GlassSurface
import com.jmnext.ui.components.LocalNexioBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberCombinedBackdrop
import com.jmnext.ui.components.nexioGlassActive
import com.jmnext.ui.components.GlassLevel
import com.jmnext.ui.components.LoadMoreFooter
import com.jmnext.ui.components.LoadingBox
import com.jmnext.ui.theme.JmTheme
import com.jmnext.ui.theme.Spacing
import com.jmnext.ui.theme.Radius
import com.jmnext.ui.components.JmIconButton

/**
 * 首页：推荐分区（横向滚动）+ 最新上架（纵向列表，滚动到底自动续加）。
 *
 * 推荐区的数据形态是**若干带标题的区块**，不是一条长列表 ——
 * 这一点由还原源码里手写的 `InterFace.ts`（`PromoteResponse`）确认。
 */
@Composable
fun HomeScreen(
    dark: Boolean,
    onToggleTheme: () -> Unit,
    onOpenComic: (ComicTarget) -> Unit,
    /** 首页 `library` 分区的作品：走作品库详情，不能当漫画 id 打开。 */
    onOpenCreatorWork: (String) -> Unit,
    onOpenSection: (PromoteSection) -> Unit,
    onOpenWeek: () -> Unit,
    modifier: Modifier = Modifier,
    /** 长按骰子去随机列表页（1.5.6）。 */
    onOpenRandomList: () -> Unit,
    /** 快捷搜索（首页的 C108 等入口）：由导航层接到搜索页的 initialQuery。 */
    onOpenSearch: (String) -> Unit = {},
) {
    val repo = LocalRepository.current
    val context = LocalContext.current
    val prefs = remember(context) { AppPrefs(SharedPrefsKeyValueStore(context, "jm_prefs")) }
    val vm: HomeViewModel = viewModel(
        factory = viewModelFactory { initializer { HomeViewModel(repo) } },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    var homeConfig by remember { mutableStateOf(prefs.homeConfig) }
    var homeSectionsRefresh by remember { mutableIntStateOf(0) }
    var showHomeSections by rememberSaveable { mutableStateOf(false) }
    // 首页三个标签：精选 / 最新 / C108（C108 直接搜关键词，结果当作一列作品）
    // Bento 的数据源（三选一）：0=连载（最新）1=C108 2=追更。
    // 只影响顶部 Bento，不影响下面的横向分区与最新列表。
    var bentoSource by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(bentoSource) {
        when (bentoSource) {
            1 -> vm.loadC108()
            2 -> vm.loadTracking()
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // 2.3.5：首页不再用固定顶栏，改成「大标题随滚动收起」的 HyperOS 式头部
        // （见 HomeContent 里的 HomeHeader / HomeCompactBar）。加载与错误态仍保留一条简单顶栏，
        // 因为它们没有可滚动的内容，大标题没有意义。
        val ready = state.sections.isNotEmpty() || state.latest.isNotEmpty() || homeConfig.sections.isNotEmpty()

        if (!ready) {
            GlassTopBar(
                title = stringResource(com.jmnext.R.string.app_name),
                subtitle = if (state.loading) stringResource(R.string.home_loading) else null,
            )
        }

        when {
            state.loading && state.sections.isEmpty() && state.latest.isEmpty() -> LoadingBox()

            state.sections.isEmpty() && state.latest.isEmpty() && state.promoteError != null ->
                ErrorBox(
                    message = state.promoteError.orEmpty(),
                    onRetry = { vm.refresh() },
                )

            // 随机本子（1.5.6）：源码在首页右下角放了一个骰子浮动按钮，
            // 点了直接进一本随机作品。这里只包在"内容已就绪"这一支里 ——
            // 加载中/加载失败时不该出现一个点了没反应的按钮。
            else -> Box(modifier = Modifier.fillMaxSize()) {
                HomeContent(
                    state = state,
                    repo = repo,
                    onOpenComic = onOpenComic,
                    onOpenCreatorWork = onOpenCreatorWork,
                    onOpenSection = onOpenSection,
                    onLoadMore = { vm.loadMore() },
                    onRetryLoadMore = { vm.retryLoadMore() },
                    onRetryRefresh = { vm.refresh(); homeSectionsRefresh++ },
                    dark = dark,
                    onOpenWeek = onOpenWeek,
                    onToggleTheme = onToggleTheme,
                    onRefresh = { vm.refresh(); homeSectionsRefresh++ },
                    onOpenSearch = onOpenSearch,
                    bentoSource = bentoSource,
                    onSelectBentoSource = { bentoSource = it },
                    onLoadMoreC108 = { vm.loadMoreC108() },
                    homeConfig = homeConfig,
                    homeSectionsRefresh = homeSectionsRefresh,
                    onEditHome = { showHomeSections = true },
                )
                DailyQuickFab(
                    repo = repo,
                    bottomInset = LocalBottomBarInset.current,
                    // 必须显式对齐：Box 里不传 align 就落在左上角
                    //（上一版就是这么跑到屏幕左上角去的）
                    modifier = Modifier.align(Alignment.BottomEnd),
                )
                RandomFab(
                    repo = repo,
                    bottomInset = LocalBottomBarInset.current,
                    onOpenComic = onOpenComic,
                    onOpenRandomList = onOpenRandomList,
                    modifier = Modifier.align(Alignment.BottomEnd),
                )
            }
        }
    }

    if (showHomeSections) {
        HomeSectionsDialog(
            initial = homeConfig,
            onChange = {
                homeConfig = it
                prefs.homeConfig = it
            },
            onDismiss = { showHomeSections = false },
        )
    }
}

@Composable
private fun HomeContent(
    state: HomeUiState,
    repo: JmRepository,
    onOpenComic: (ComicTarget) -> Unit,
    onOpenCreatorWork: (String) -> Unit,
    onOpenSection: (PromoteSection) -> Unit,
    onLoadMore: () -> Unit,
    onRetryLoadMore: () -> Unit,
    onRetryRefresh: () -> Unit,
    dark: Boolean,
    onOpenWeek: () -> Unit,
    onToggleTheme: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSearch: (String) -> Unit,
    bentoSource: Int,
    onSelectBentoSource: (Int) -> Unit,
    onLoadMoreC108: () -> Unit,
    homeConfig: HomeConfig,
    homeSectionsRefresh: Int,
    onEditHome: () -> Unit,
) {
    val c = JmTheme.colors
    // 大标题随列表滚动收起：0 = 完全展开，1 = 已收起（显示紧凑顶栏）
    val listState = rememberLazyListState()
    // 顶栏收起进度：大标题滚出去多少，它就浮上来多少（0..1）。
    // 大标题与顶栏**共用**这一个值，才能在同一个时刻完成交叉淡化。
    val collapse = rememberHomeCollapse(listState)
    // 版面可换：Bento 精选 / 经典列表（纯列表，不推图）
    val bento = com.jmnext.ui.LocalUiOptions.current.homeLayout == com.jmnext.ui.HomeLayout.Bento
    val bentoFeed = when (bentoSource) {
        1 -> state.c108
        2 -> state.tracking
        else -> state.latest
    }
    // 三个标签的状态由 HomeScreen 持有（切到 C108 时要触发它自己的加载）

    // 服务端的 promote 会一次性回几十个分区（实测 40+，且标题大量重复），
    // 全部铺成横向行会让首页变成一条没有尽头的滚轴，也失去了「推荐」的意义。
    // 因此默认只展开前几个，其余按需追加。
    var visibleSections by rememberSaveable { mutableIntStateOf(INITIAL_SECTIONS) }
    val sections = state.sections.filter { it.content.isNotEmpty() }.take(visibleSections)

    // 1.5.3：「你追的连载里哪些更新了」。
    //
    // 数据来自**服务端的通知**（`comic_follow`）—— 作品更新时服务端就写了一条通知，
    // 未读的那批里带的作品 id 就是要打标记的。**不要**在客户端拿阅读时间去猜：
    // 那既不准（分不清"更新的是不是我看过的那话"）又白白多一次判断。
    //
    // 仍然**不认分区标题、也不认分区 id**：哪一行里有这些作品，那一行标题旁就显示计数，
    // 所以服务端改标题文案（实测带「→右滑看更多→」）不会让标记消失。
    val repoForNotify = LocalRepository.current
    val loggedIn = repoForNotify.auth.isLoggedIn
    val updatedIds by produceState(initialValue = emptySet<String>(), loggedIn) {
        value = if (!loggedIn) {
            emptySet()
        } else {
            runCatching {
                repoForNotify.notifications(type = NotificationItem.TYPE_COMIC_FOLLOW)
                    .list.filterNot { it.isRead }
                    .flatMap { it.followedUpdates() }
                    .mapNotNull { it.comicIdText }
                    .toSet()
            }.getOrDefault(emptySet())
        }
    }

    // **同一部作品出现在两个分区里时，两张卡不挂共享键。**
    //
    // 首页是唯一"一屏里有好几条列表"的页面（分类 / 搜索 / 更多 / 周刊各自只有一条列表，
    // 而它们都用 `items(key = { it.id })`，同一个列表里不可能有两个相同的 id）。
    // 两条分区同时可见时，同一部作品的两张卡会挂着**同一个共享键**，共享元素只看 key、
    // 不看"这两处是不是同一页里的兄弟"，于是会把这两张卡当成"一张变成了另一张"来播 ——
    // 明明只是滚动列表，却有一张封面从这张卡飞到那张卡（见 LocalSharedElementEnabled）。
    //
    // 重复出现的作品索性不参与：它本来就有两张，往哪张飞都是错的。
    // 代价是"从这两张卡进详情"没有封面动画 —— 这是按「重复的作品不放动画」
    // 这条规则有意为之的，非重复作品的"列表 → 详情"完全不受影响。
    val tagBlocker = LocalTagBlocker.current
    // 标签屏蔽（1.5.1）：列表接口不返回标签，命中集合是**异步**补上来的。
    //
    // 这里**只保留 StateFlow、不收集**（1.6.0）。原来在函数体里收集，于是后台每扫出一条结果
    // 都会重组**整个首页**（所有分区 + 最新列表），而它其实只被下面某一行用到。
    // 收集下沉到那一行里，重组范围就只剩那一行。
    val hiddenFlow = remember(tagBlocker) {
        tagBlocker?.hidden ?: MutableStateFlow(emptySet<String>())
    }
    // 最新上架那条列表要用（LazyListScope 不是 composable，无法把收集下沉到它内部）
    val latestHiddenIds by hiddenFlow.collectAsStateWithLifecycle()

    val duplicatedComicIds = remember(sections) {
        sections.asSequence()
            .flatMap { it.content.asSequence() }
            .groupingBy { it.id }
            .eachCount()
            .filterValues { it > 1 }
            .keys
    }

    Box(modifier = Modifier.fillMaxSize()) {
    // 首页的紧凑玻璃顶栏压在滚动内容上：采「环境底 + 滚动内容」这一层，玻璃里既能
    // 透出下面滚过的漫画，也不会在内容稀疏处丢掉背景。只有真会走 SoftGlass 时才录。
    val glassActive = nexioGlassActive()
    val ambientBackdrop = LocalNexioBackdrop.current
    val homeContentBackdrop = rememberLayerBackdrop(recordScale = 0.5f)
    val homeSampleBackdrop = if (ambientBackdrop != null) {
        rememberCombinedBackdrop(ambientBackdrop, homeContentBackdrop)
    } else {
        homeContentBackdrop
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().then(
            if (glassActive && collapse > 0f) Modifier.layerBackdrop(homeContentBackdrop, alwaysRecord = true) else Modifier,
        ),
        // 底栏是悬浮的：内容从它后面穿过去，这里留出能把它滚出去的空间
        contentPadding = PaddingValues(bottom = Spacing.xxl + LocalBottomBarInset.current),
        // 分区之间要拉开：原来 16dp，横向卡片行挨得太近，看不出「这是另一块」
        verticalArrangement = Arrangement.spacedBy(Spacing.xl),
    ) {
        item(key = "home-header") {
            HomeHeader(
                loading = state.loading,
                collapse = collapse,
                dark = dark,
                onOpenWeek = onOpenWeek,
                onRefresh = onRefresh,
                onToggleTheme = onToggleTheme,
                onEditHome = onEditHome,
            )
        }

        if (homeConfig.showBento) {
            // 顶部唯一的 Bento：数据源由三选一切换，下面仍然是横向分区 + 最新列表
            item(key = "bento-source-tabs") {
                HomeTabs(selected = bentoSource, onSelect = onSelectBentoSource)
            }
            if (bento && bentoFeed.isNotEmpty()) {
                item(key = "featured-bento") {
                    // 标签屏蔽：与下面的分区行一样，把异步命中的 id 在**这一格内部**收集，
                    // 避免每扫出一条结果就重组整个首页（2.5.0 修复 Bento 未过滤的问题）
                    val hidden by hiddenFlow.collectAsStateWithLifecycle()
                    val visible = remember(bentoFeed, hidden) {
                        bentoFeed.filterNot { it.id in hidden }
                    }
                    // 可见条目触发标签抓取；没有规则时 request 内部直接返回
                    LaunchedEffect(bentoFeed) {
                        bentoFeed.take(8).forEach { tagBlocker?.request(it.id) }
                    }
                    if (visible.isNotEmpty()) {
                        BentoGrid(
                            items = visible.take(4),
                            dark = dark,
                            coverUrl = { repo.coverUrl(it) },
                            onOpen = { comic, cover ->
                                onOpenComic(ComicTarget(comic.id, cover, comic.name.orEmpty()))
                            },
                        )
                    }
                }
            }

        }

        // 用户自定义栏目（2.6.3）
        if (homeConfig.sections.isNotEmpty()) {
            item(key = "custom-home-sections") {
                CustomHomeSections(
                    config = homeConfig,
                    repo = repo,
                    refreshTick = homeSectionsRefresh,
                    onOpenComic = onOpenComic,
                )
            }
        }

        if (homeConfig.showRecommend) {
            // 推荐分区
            sections.forEach { section ->
                if (section.content.isEmpty()) return@forEach
                val isLibrary = section.isLibrary

                item(key = "sec-${section.id}-head") {
                    HomeSectionHeader(
                        title = section.title.orEmpty(),
                        onMore = { onOpenSection(section) },
                        updatedCount = if (isLibrary) 0 else section.content.count { it.id in updatedIds },
                    )
                }
                item(key = "sec-${section.id}-row") {
                    // 只在这一行里收集：后台扫标签的结果变化时，重组范围是这一行而不是整页
                    val hiddenIds by hiddenFlow.collectAsStateWithLifecycle()
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = Spacing.lg),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        // 命中标签规则的作品直接滤掉（标签是异步取回来的，所以列表会随结果收敛）。
                        itemsIndexed(
                            items = section.content.filterNot { it.id in hiddenIds },
                            key = { _, it -> it.id },
                            // 同一行里都是封面卡：声明 contentType，列表可跨 section 复用同一批组合
                            contentType = { _, _ -> "cover" },
                        ) { index, comic ->
                            // 条目可见才去取它的详情（拿标签）。**没有标签规则时 request 内部首行就返回**，
                            // 一个请求都不会发；并发上限与缓存都在解析器里。
                            // 书库的作品 id 不是漫画 id；不要拿它去查标签/屏蔽或开漫画详情。
                            LaunchedEffect(comic.id, isLibrary) { if (!isLibrary) tagBlocker?.request(comic.id) }
                            // 封面地址顺手算一次：卡片自己要用，导航参数也要用
                            val cover = repo.coverUrl(comic)
                            ComicCard(
                                item = comic,
                                coverUrl = cover,
                                // 封面与标题跟着路由一起走：详情页第一帧才有"触发后的位置"
                                onClick = {
                                    if (isLibrary) {
                                        onOpenCreatorWork(comic.id)
                                    } else {
                                        onOpenComic(ComicTarget(comic.id, cover, comic.name.orEmpty()))
                                    }
                                },
                                onLongClick = if (isLibrary) null else com.jmnext.ui.rememberComicLongPress(comic),
                                sharedKey = if (isLibrary || comic.id in duplicatedComicIds) {
                                    null
                                } else {
                                    jmComicSharedKey(comic.id)
                                },
                                updated = !isLibrary && comic.id in updatedIds,
                                // 首屏按序号错开淡入；被滤掉时下面的条目**平滑上移**而不是跳一下
                                modifier = Modifier.jmAnimateItem(this).jmEnterStagger(index),
                            )
                        }
                    }
                }
            }

            if (state.promoteError != null && state.sections.isEmpty()) {
                item { ErrorBox(message = state.promoteError, onRetry = onRetryRefresh) }
            }

            // 还有未展开的分区时给一个入口，避免默认就堆出几十行
            val remaining = state.sections.count { it.content.isNotEmpty() } - sections.size
            if (remaining > 0) {
                item(key = "more-sections") {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg),
                        contentAlignment = Alignment.Center,
                    ) {
                        // 与分区标题旁的「更多」用同一种玻璃胶囊，而不是裸文字按钮
                        GlassSurface(
                            level = GlassLevel.Card,
                            shape = RoundedCornerShape(Radius.pill),
                cornerRadius = Radius.pill,
                            onClick = { visibleSections += SECTION_STEP },
                        ) {
                            Text(
                                text = stringResource(R.string.home_expand_more, remaining),
                                style = MaterialTheme.typography.labelSmall,
                                color = JmTheme.colors.accent,
                                modifier = Modifier.padding(
                                    horizontal = Spacing.lg,
                                    vertical = Spacing.sm,
                                ),
                            )
                        }
                    }
                }
            }

        }

        if (homeConfig.showLatest) {
            // 最新上架
            item(key = "latest-head") { HomeSectionHeader(stringResource(R.string.home_latest)) }

            if (state.latestError != null && state.latest.isEmpty()) {
                item { ErrorBox(message = state.latestError, onRetry = onRetryRefresh) }
            }

            // 最新上架也要过屏蔽：与上面的分区同一套（标签异步取回，命中即滤掉）。
            // 注：这里的集合在父级收集，后台每扫出一条结果会让本列表重组一次——这是把过滤做在
            // 同一个 LazyColumn 里的代价（LazyListScope 不是 composable 作用域，无法下沉到这一行）。
            itemsIndexed(
                items = state.latest.filterNot { it.id in latestHiddenIds },
                key = { _, it -> "latest-${it.id}" },
            ) { index, comic ->
                LaunchedEffect(comic.id) { tagBlocker?.request(comic.id) }
                val cover = repo.coverUrl(comic)
                Box(Modifier.padding(horizontal = Spacing.lg).jmEnterStagger(index)) {
                    ComicRow(
                        item = comic,
                        coverUrl = cover,
                        onClick = {
                            onOpenComic(ComicTarget(comic.id, cover, comic.name.orEmpty()))
                        },
                        onLongClick = com.jmnext.ui.rememberComicLongPress(comic),
                    )
                }
            }

            if (state.latest.isNotEmpty()) {
                item(key = "latest-more") {
                    LoadMoreFooter(
                        loading = state.loadingMore,
                        error = state.loadMoreError,
                        exhausted = state.latestExhausted,
                        onLoadMore = onLoadMore,
                        onRetry = onRetryLoadMore,
                    )
                }
            }
        }

    }

    CompositionLocalProvider(LocalNexioBackdrop provides homeSampleBackdrop) {
        HomeCompactBar(
            progress = collapse,
            dark = dark,
            onOpenWeek = onOpenWeek,
            onRefresh = onRefresh,
            onToggleTheme = onToggleTheme,
            onEditHome = onEditHome,
        )
    }
    }
}

/** 首页默认展开的推荐分区数。 */
private const val INITIAL_SECTIONS = 3

/** 每次「展开更多」追加的分区数。 */
private const val SECTION_STEP = 6

/**
 * 分区标题 + 「更多」入口。
 *
 * 「更多」是必要的而不只是装饰：首页每个分区只给十几条（`promote` 的分区字段就那么长），
 * 而服务端为每个分区准备了完整列表（`promote_list`）。少了这个入口，
 * 分区标题里那句「→右滑看更多→」（实测第一个分区的标题就是这个）就成了空话 ——
 * 用户能滑到的只有首页带出来的那一小段。
 */
/** 顶部 Bento 的数据源切换（连载 / C108 / 追更），与创作者页共用同一套胶囊组件。 */
@Composable
private fun HomeTabs(selected: Int, onSelect: (Int) -> Unit) {
    com.jmnext.ui.components.JmSegmentedPills(
        options = listOf(
            stringResource(R.string.home_feed_serial),
            "C108",
            stringResource(R.string.home_feed_tracking),
        ),
        selected = selected,
        onSelect = onSelect,
    )
}

/**
 * Bento 精选栅格（2.4.0）。
 *
 * 一大三小：左边一张竖长图（主推），右边三张横条。官方客户端与 HyperOS 的首页
 * 都是这种"不等宽"的版面，而不是把作品排成一样大小的格子 —— 后者一眼就是列表。
 */
@Composable
private fun BentoGrid(
    items: List<com.jmnext.data.remote.dto.ListItem>,
    dark: Boolean,
    coverUrl: (com.jmnext.data.remote.dto.ListItem) -> String,
    onOpen: (com.jmnext.data.remote.dto.ListItem, String) -> Unit,
) {
    val big = items.first()
    val rest = items.drop(1).take(3)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.lg)
            .height(340.dp),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        BentoTile(
            item = big,
            dark = dark,
            coverUrl = coverUrl(big),
            onOpen = { onOpen(big, coverUrl(big)) },
            big = true,
            index = 0,
            modifier = Modifier.weight(1.25f).fillMaxHeight(),
        )
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            rest.forEach { comic ->
                BentoTile(
                    item = comic,
                    dark = dark,
                    coverUrl = coverUrl(comic),
                    onOpen = { onOpen(comic, coverUrl(comic)) },
                    big = false,
                    index = rest.indexOf(comic) + 1,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }
    }
}

/** Bento 里的一格：封面 + 渐变 + 标题；大格额外给「开始阅读」。 */
@Composable
private fun BentoTile(
    item: com.jmnext.data.remote.dto.ListItem,
    dark: Boolean,
    coverUrl: String,
    onOpen: () -> Unit,
    big: Boolean,
    modifier: Modifier = Modifier,
    /** 入场错峰序号（0 为大格，1.. 为右侧三条），每格延后 45ms。 */
    index: Int = 0,
) {
    // 入场：淡入 + 上浮 10dp，错峰出现 —— 一屏四格同时"啪"地出现很像刷新，
    // 依次落下更像杂志版面在排版。
    var shown by remember(item.id) { mutableStateOf(false) }
    LaunchedEffect(item.id) {
        kotlinx.coroutines.delay(index * 45L)
        shown = true
    }
    val enterAlpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = com.jmnext.ui.theme.JmMotionTable(
            com.jmnext.ui.theme.Styles.of(com.jmnext.ui.theme.ThemeStyle.Default).motion,
        ).listEnter.tween(),
        label = "bentoAlpha",
    )
    val enterRise by animateFloatAsState(
        targetValue = if (shown) 0f else 10f,
        animationSpec = com.jmnext.ui.theme.JmMotionTable(
            com.jmnext.ui.theme.Styles.of(com.jmnext.ui.theme.ThemeStyle.Default).motion,
        ).listEnter.tween(),
        label = "bentoRise",
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                alpha = enterAlpha
                translationY = enterRise.dp.toPx()
            }
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(Radius.lg))
            .clickable(onClick = onOpen),
    ) {
        coil3.compose.AsyncImage(
            model = coverUrl,
            contentDescription = item.name,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = Modifier.matchParentSize(),
        )
        Box(
            Modifier.matchParentSize().background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(
                        com.jmnext.ui.theme.Overlay.scrim.copy(alpha = 0f),
                        // 夜间遮罩更重一档：深色下图片本身更暗，白字的可读余量更小
                        if (dark) {
                            com.jmnext.ui.theme.Overlay.scrim.copy(alpha = 0.97f)
                        } else {
                            com.jmnext.ui.theme.Overlay.scrim
                        },
                    ),
                ),
            ),
        )
        Column(
            modifier = Modifier.align(Alignment.BottomStart).padding(Spacing.sm),
        ) {
            Text(
                text = item.name.orEmpty(),
                style = if (big) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelMedium,
                color = com.jmnext.ui.theme.Overlay.onImage,
                maxLines = if (big) 2 else 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (big) {
                item.author?.takeIf { it.isNotBlank() }?.let { author ->
                    Text(
                        text = author,
                        style = MaterialTheme.typography.labelSmall,
                        color = com.jmnext.ui.theme.Overlay.onImageSecondary,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.height(Spacing.xs))
                Box(
                    modifier = Modifier
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(Radius.pill))
                        .background(com.jmnext.ui.theme.Overlay.pill)
                        .padding(horizontal = Spacing.sm, vertical = Spacing.xxs),
                ) {
                    Text(
                        text = stringResource(R.string.detail_start),
                        style = MaterialTheme.typography.labelSmall,
                        color = com.jmnext.ui.theme.Overlay.onPill,
                    )
                }
            }
        }
    }
}

/**
 * 首页大标题（2.3.5，HyperOS 式）。
 *
 * 之前首页和其它页一样用固定顶栏 + 小号标题，整屏像"列表页"。现在标题是滚动内容的一部分：
 * 大字号、留白更大，动作图标跟在标题右侧；滚上去之后由 [HomeCompactBar] 接管。
 */
@Composable
private fun HomeHeader(
    loading: Boolean,
    /** 收起进度 0..1：标题与右侧动作图标随它淡出，和 [HomeCompactBar] 交叉。 */
    collapse: Float,
    dark: Boolean,
    onOpenWeek: () -> Unit,
    onRefresh: () -> Unit,
    onToggleTheme: () -> Unit,
    onEditHome: () -> Unit,
) {
    val c = JmTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.md, bottom = Spacing.sm),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            // 交叉淡化：顶栏的字浮上来的同时，这里的大标题和图标退掉。
            // 不做的话两者会同时在场，屏幕上出现两个「JMNeXt」和两套图标（滚动截图里很明显）。
            modifier = Modifier.graphicsLayer {
                alpha = 1f - collapse
                translationY = -collapse * 8.dp.toPx()
            },
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(com.jmnext.R.string.app_name),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    color = c.text,
                )
                Text(
                    text = if (loading) stringResource(R.string.home_loading) else stringResource(R.string.home_latest),
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary,
                )
            }
            JmIconButton(onClick = onEditHome) {
                Icon(Icons.Filled.GridView, contentDescription = stringResource(R.string.home_sections_edit), tint = c.accent, modifier = Modifier.size(22.dp))
            }
            JmIconButton(onClick = onOpenWeek) {
                Icon(Icons.Filled.CalendarMonth, contentDescription = stringResource(R.string.home_weekly), tint = c.accent, modifier = Modifier.size(22.dp))
            }
            JmIconButton(onClick = onRefresh) {
                Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.home_refresh), tint = c.accent, modifier = Modifier.size(22.dp))
            }
            JmIconButton(onClick = onToggleTheme) {
                Icon(
                    imageVector = if (dark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                    contentDescription = if (dark) stringResource(R.string.home_to_light) else stringResource(R.string.home_to_dark),
                    tint = c.accent,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

/**
 * 首页大标题的"收起进度"（0..1）。
 *
 * 取自头部条目的**真实布局**：`已滚过距离 / (头部高度 - 顶栏高度)`。
 * 顶栏高度必须把状态栏 inset 算进去 —— 少算那一段会让进度提前到 1，
 * 大标题的副标题和那排胶囊就会从还没完全收起的栏底下露出来。
 *
 * 为什么不用 `firstVisibleItemIndex > 0`：那是布尔开关，滚过第一项时顶栏"啪"地出现，
 * 没有过渡；跟手的东西要连续，不能让手指滚了半天、界面一直没反应然后突然跳一下。
 */
@Composable
private fun rememberHomeCollapse(listState: androidx.compose.foundation.lazy.LazyListState): Float {
    val density = LocalDensity.current
    val barHeightPx = with(density) { 56.dp.toPx() } + WindowInsets.statusBars.getTop(density)
    val progress by remember(listState, barHeightPx) {
        derivedStateOf {
            val info = listState.layoutInfo
            val header = info.visibleItemsInfo.firstOrNull { it.key == "home-header" }
            when {
                header != null -> {
                    val scrolled = (-header.offset).toFloat()
                    val span = (header.size - barHeightPx).coerceAtLeast(1f)
                    (scrolled / span).coerceIn(0f, 1f)
                }
                // 头部已完全滚出：稳定收起。空列表时保持 0，别让顶栏凭空出现。
                info.visibleItemsInfo.isNotEmpty() -> 1f
                else -> 0f
            }
        }
    }
    return progress
}

/**
 * 紧凑顶栏：大标题滚出去的过程中浮现。
 *
 * 2.6.1.2 之前是 `firstVisibleItemIndex > 0` 的**布尔开关**：大标题滚到第二项时顶栏"啪"地出现，
 * 没有淡入、没有位移，手感和其它地方（底栏、工具栏都有缓动）完全不是一套 —— 这就是"僵"。
 *
 * 现在改成**跟着滚动线性浮现**：
 * - 进度取自大标题头部的真实布局（`layoutInfo` 里 key = `home-header` 的那一项）：
 *   `已滚过的距离 / (头部高度 - 顶栏高度)`，所以手指滚到哪儿、顶栏就浮到哪儿，不会有阈值跳变；
 * - 透明度与位移都由这一个进度驱动（往上滑入 24px），不做弹簧 —— 跟手的东西不能有惯性延迟；
 * - 大标题滚没之后进度恒为 1，此后顶栏是稳定的实心一条。
 *
 * 不再在栏外压纯色渐变：额外刷色会让栏变成一块发雾的色板（2.6.1 踩过这个坑，见 docs/STATE.md）。
 * 这里靠玻璃自己的 Flyout 档（最不透的一档）压住背后的卡片，因为顶栏下面永远是滚动内容。
 */
@Composable
private fun HomeCompactBar(
    progress: Float,
    dark: Boolean,
    onOpenWeek: () -> Unit,
    onRefresh: () -> Unit,
    onToggleTheme: () -> Unit,
    onEditHome: () -> Unit,
) {
    val c = JmTheme.colors
    if (progress <= 0f) return
    GlassSurface(
        // 状态栏 padding 要加在**内层**：加在 GlassSurface 上会让表面本身从状态栏下方开始，
        // 于是滚动的分区标题会露在状态栏那条缝里，和顶栏文字叠在一起（截图实测）。
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                // 底板在前 15% 的滚动距离内就拉满不透明度（smoothstep，起止都平滑）。
                //
                // 线性淡入时，中段那一下背后滚上去的分区标题会从半透明的栏里透出来、
                // 和「JMNeXt」叠成"两层字"——这个窗口期必须短到几乎看不见。
                // 底板拉满之后，栏就是一块稳定的玻璃，只是位置跟着手指走。
                val t = (progress / 0.15f).coerceIn(0f, 1f)
                alpha = t * t * (3f - 2f * t)
                // 往上滑入一点点：纯粹淡入会像"贴上去的一块"，
                // 带一点位移才像"从状态栏里推出来的"
                translationY = (1f - progress) * -16.dp.toPx()
            },
        // 顶栏用最不透的一档：它下面永远压着正在滚动的卡片和分区标题，
        // 72%（Raised）时那些文字会从栏里透出来，和「JMNeXt」叠成两层字。
        level = GlassLevel.Flyout,
        shape = RectangleShape,
        cornerRadius = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // 文字比底板晚出现：底板先滑到位、字再浮上来，就不会出现
                // "半透明的栏 + 栏里的字 + 背后滚上来的字"三层叠在一起的窗口。
                // 在玻璃**内部**再补一层底色（不是栏外刷色）：Flyout 档玻璃本身是 85% 左右，
                // 背后正好滚过亮色封面时，「JMNeXt」会被图片顶掉、读不出来。
                // 这一层把有效不透明度抬到 ~95%，同时仍然是玻璃的边缘与高光，不会变成色板。
                // 注意：surfaceMica 自带 alpha（约 0.6），再 copy(alpha=0.58) 实际只有 35% 遮挡，
                // 背后滚过亮色封面时照样透。这里用**实色** surface2，把有效遮挡抬到 92%。
                .background(c.surface2.copy(alpha = 0.92f))
                .graphicsLayer { alpha = progress.pow(1.6f) }
                .statusBarsPadding()
                .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(com.jmnext.R.string.app_name),
                // 与其它页顶栏同一个字号来源（见 topBarTitleStyle）：
                // 首页这条曾经自己写死 titleMedium，比其它页小一档。
                style = topBarTitleStyle(),
                color = c.text,
                modifier = Modifier.weight(1f),
            )
            JmIconButton(onClick = onEditHome) {
                Icon(Icons.Filled.GridView, contentDescription = stringResource(R.string.home_sections_edit), tint = c.accent, modifier = Modifier.size(20.dp))
            }
            JmIconButton(onClick = onOpenWeek) {
                Icon(Icons.Filled.CalendarMonth, contentDescription = stringResource(R.string.home_weekly), tint = c.accent, modifier = Modifier.size(20.dp))
            }
            JmIconButton(onClick = onRefresh) {
                Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.home_refresh), tint = c.accent, modifier = Modifier.size(20.dp))
            }
            JmIconButton(onClick = onToggleTheme) {
                Icon(
                    imageVector = if (dark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                    contentDescription = if (dark) stringResource(R.string.home_to_light) else stringResource(R.string.home_to_dark),
                    tint = c.accent,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/**
 * 首页的分区头：共享 [SectionTitle] + 可选「更新了 N 部」徽章 + 「更多」胶囊。
 *
 * 2.3.4.x 改名为 [HomeSectionHeader]：此前它也叫 SectionTitle，和 `ui/components/SectionTitle`
 * 重名，读代码时很容易以为首页在自绘标题。
 */
@Composable
private fun HomeSectionHeader(
    title: String,
    onMore: (() -> Unit)? = null,
    /** 这一行里"你追的、且更新了"的作品数。0 表示不显示标记。 */
    updatedCount: Int = 0,
) {
    val c = JmTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        // 标题层级统一走 SectionTitle（它内部处理「服务端把提示写进标题」的裁剪）
        SectionTitle(text = title, modifier = Modifier.weight(1f))
        if (updatedCount > 0) {
            // 只在**真的有**更新时才出现：没有更新的日子这一行保持干净，
            // 否则每天都挂着一个「0 部更新」，提示很快就没人看了
            Text(
                text = stringResource(R.string.home_tracking_updated, updatedCount),
                style = MaterialTheme.typography.labelSmall,
                color = c.textOnAccent,
                modifier = Modifier
                    .clip(RoundedCornerShape(Radius.pill))
                    .background(c.accent)
                    .padding(horizontal = Spacing.sm, vertical = Spacing.xxs),
            )
        }
        if (onMore != null) {
            // 玻璃小胶囊而不是裸文字按钮：与卡片同一套表面语言，点击区域也更大
            GlassSurface(
                // 胶囊本身只有 ~28dp 高，点起来很考手指；minimumInteractiveComponentSize
                // 只放大触摸区域、不改视觉尺寸，符合 Material 的 48dp 最小可点标准。
                modifier = Modifier.minimumInteractiveComponentSize(),
                level = GlassLevel.Card,
                shape = RoundedCornerShape(Radius.pill),
                            cornerRadius = Radius.pill,
                onClick = onMore,
            ) {
                Text(
                    text = stringResource(R.string.home_more),
                    style = MaterialTheme.typography.labelSmall,
                    color = c.accent,
                    modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs),
                )
            }
        }
    }
}
