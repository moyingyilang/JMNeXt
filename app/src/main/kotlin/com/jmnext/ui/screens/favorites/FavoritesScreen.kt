package com.jmnext.ui.screens.favorites
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import com.jmnext.R
import com.jmnext.data.prefs.FavoriteEntry
import com.jmnext.data.prefs.HistoryEntry
import com.jmnext.data.prefs.FavoriteStore
import com.jmnext.data.prefs.HistoryStore

import com.jmnext.icons.automirrored.filled.DriveFileMove
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.jmnext.icons.filled.BookmarkBorder
import com.jmnext.icons.filled.DeleteOutline
import com.jmnext.icons.filled.DriveFileMove
import com.jmnext.icons.filled.Folder
import com.jmnext.icons.filled.History
import com.jmnext.icons.filled.NotificationsNone
import com.jmnext.icons.filled.NotificationsOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.jmnext.data.JmRepository
import com.jmnext.data.remote.dto.FavoriteFolder
import com.jmnext.data.remote.dto.ListItem
import com.jmnext.ui.ComicTarget
import com.jmnext.ui.LocalRepository
import com.jmnext.ui.components.GlassSurface
import com.jmnext.ui.components.GlassLevel
import com.jmnext.ui.components.ComicRow
import com.jmnext.ui.components.jmAnimateItem
import com.jmnext.ui.components.ErrorBox
import com.jmnext.ui.components.GlassTopBar
import com.jmnext.ui.components.LoadMoreFooter
import com.jmnext.ui.components.LoadingBox
import com.jmnext.ui.components.MessageState
import com.jmnext.ui.theme.JmTheme
import com.jmnext.ui.theme.Spacing
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.jmnext.ui.components.JmIconButton
import com.jmnext.ui.components.JmTextField

/**
 * 账号相关列表的两种形态。
 *
 * 数据形态与分页方式一致（都交给同一个 `ComicList` 渲染、每页 20 条），
 * 因此共用一个 ViewModel；差异只有接口与「收藏支持收藏夹」这一点。
 */
enum class AccountListKind(
    @StringRes val titleRes: Int,
    val icon: ImageVector,
    @StringRes val emptyHintRes: Int,
) {
    Favorites(com.jmnext.R.string.fav_title, Icons.Filled.BookmarkBorder, com.jmnext.R.string.fav_empty),
    History(com.jmnext.R.string.hist_title, Icons.Filled.History, com.jmnext.R.string.hist_empty),
    /**
     * 追更。
     *
     * 与前两者的两点不同：列表接口是 **POST**（`album_tracking`），
     * 而且服务端有上限（官方界面写着 500）—— 因此这一屏不显示「共 N 项」而是「N / 500」。
     */
    Tracking(com.jmnext.R.string.tracking_title, Icons.Filled.NotificationsNone, com.jmnext.R.string.tracking_empty),
    ;

    /** 追更上限，与官方界面一致。 */
    val limit: Int? get() = if (this == Tracking) 500 else null
}

data class AccountListUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val loggedIn: Boolean = false,
    val items: List<ListItem> = emptyList(),
    val folders: List<FavoriteFolder> = emptyList(),
    val selectedFolder: String = "",
    val total: Int = 0,
    val loadingMore: Boolean = false,
    /** 续加失败的原因。与 [error] 分开：见 [AccountListViewModel.loadMore]。 */
    val loadMoreError: String? = null,
    /** 已经到底（服务端给出 total 时按总数判断，否则以「本页为空」为准）。 */
    val exhausted: Boolean = false,
    /** 收藏夹操作的结果提示，展示一次后清除。 */
    val notice: String? = null,
    @StringRes val noticeRes: Int? = null,
    val noticeArg: String? = null,
    /** 每条数据的来源（aid -> "local"/"account"），界面据此标注。 */
    val sources: Map<String, String> = emptyMap(),
)

/** 本地库命名空间：与账号无关，换号/退登都不影响它。 */
private const val LOCAL_NS = com.jmnext.data.prefs.LOCAL_NAMESPACE

/**
 * 并集合并：本地条目全部保留（本地优先），账号条目只补充本地没有的。
 *
 * 「本地优先」体现在两处：同一作品两边都有时保留本地那条（字段也以本地为准）；
 * 排序上本地在前，账号在后。这样用户新加的东西永远在最上面。
 */
private fun mergeFavorites(
    local: List<FavoriteEntry>,
    account: List<FavoriteEntry>,
    deleted: Set<String> = emptySet(),
): List<FavoriteEntry> {
    val seen = local.mapTo(HashSet()) { it.aid }
    return local.sortedByDescending { it.addedAt } +
        account.filterNot { it.aid in seen || it.aid in deleted }.sortedByDescending { it.addedAt }
}

private fun mergeHistory(local: List<HistoryEntry>, account: List<HistoryEntry>): List<HistoryEntry> {
    val seen = local.mapTo(HashSet()) { it.aid }
    return local.sortedByDescending { it.updatedAt } +
        account.filterNot { it.aid in seen }.sortedByDescending { it.updatedAt }
}

class AccountListViewModel(
    private val repo: JmRepository,
    private val kind: AccountListKind,
    /** 本地历史/收藏：**本地优先**，服务端只用于首次导入（2.2.1 起）。 */
    private val historyStore: HistoryStore,
    private val favoriteStore: FavoriteStore,
    /** 每次调用取当前账号的命名空间 —— 不能用构造期定死的值（换号/登录后要换）。 */
    private val namespace: () -> String,
) : ViewModel() {

    // 登录态用当前真实值做初值：默认值 false 会让已登录用户在首帧看到「需要登录」
    private val _state = MutableStateFlow(AccountListUiState(loggedIn = repo.auth.isLoggedIn))
    val state: StateFlow<AccountListUiState> = _state.asStateFlow()

    /** 收藏与历史都是每页 20 条，与官方一致。 */
    private val pageSize = 20
    private var page = 1

    /** 每次重新加载（换收藏夹、回到前台刷新）自增的世代号，用于丢弃过期的「加载更多」结果。 */
    private var generation = 0

    // 不再在 init 里加载：改由界面的 ON_RESUME 触发，这样「从详情页取消收藏后返回」
    // 也会重新拉取，而不是显示进入本页那一刻的旧快照。
    fun consumeNotice() = _state.update { it.copy(notice = null) }

    /**
     * 拉取第一页。
     *
     * @param silent 后台刷新（页面回到前台、收藏夹编辑完）用 true：**不清空当前内容、不显示整屏转圈**。
     *   之前每次回到本页都会把 `loading` 置真，于是列表被一个居中的转圈替换掉，
     *   `LazyColumn` 离开组合、内部滚动状态随之注销 —— 深翻到第 60 条、进详情看一眼再返回，
     *   就会被打回第一条。刷新是为了让数据变新，不该顺手把用户的位置也重置掉。
     */
    fun load(silent: Boolean = false) {
        val loggedIn = repo.auth.isLoggedIn
        val keepContent = silent && _state.value.items.isNotEmpty()
        _state.update {
            it.copy(
                loading = !keepContent,
                error = null,
                loadMoreError = null,
                loadingMore = false,
                loggedIn = loggedIn,
            )
        }
        // 收藏/历史都有**本地库**，未登录也能看（这正是「未登录看不见收藏和历史」的修复）。
        // 只有追更列表完全依赖服务端，未登录时确实无可显示。
        if (!loggedIn && kind == AccountListKind.Tracking) {
            _state.update { it.copy(loading = false, items = emptyList(), total = 0, sources = emptyMap()) }
            return
        }

        generation++
        val gen = generation
        viewModelScope.launch {
            page = 1
            val result = runCatching {
                if (loggedIn) repo.bootstrap()
                when (kind) {
                    AccountListKind.Favorites -> {
                        // 并集 + 本地优先：本地条目永远保留（换号、退登后都还在），
                        // 账号条目只补充本地没有的。来源逐条记进 sources 供界面标注。
                        val local = favoriteStore.all(LOCAL_NS).map { e -> e.copy(source = "local") }
                        // 2.3.4.0：账号收藏也改成**全量**拉取（历史同款分页守卫），
                        // 否则登录用户只能看到第一页 20 条。
                        val account = if (loggedIn) loadAllAccountFavorites() else null
                        val remote = account?.first.orEmpty()
                        val merged = mergeFavorites(local, remote, favoriteStore.tombstones(LOCAL_NS))
                        _state.update { it.copy(sources = merged.associate { e -> e.aid to e.source }) }
                        Triple(merged.map { it.toListItem() }, account?.second ?: emptyList(), merged.size)
                    }
                    AccountListKind.History -> {
                        // 2.3.4.0：本地记录优先（真实阅读时间），服务端历史**全量**拉一次沉底。
                        // 服务端没有时间字段（实测），所以导入条目用"比本地最小时间还早、按服务端顺序递增"
                        // 的合成时间，保证它们永远排在本地记录之后，且彼此顺序稳定。
                        val local = historyStore.all(LOCAL_NS).map { e -> e.copy(source = "local") }
                        val remote = if (loggedIn) loadAllAccountHistory() else emptyList()
                        val localIds = local.mapTo(HashSet()) { it.aid }
                        val fresh = remote.filterNot { it.aid in localIds }
                        if (fresh.isNotEmpty()) {
                            // 合成时间的基准必须 ≤ 当前时间：本地为空时若用 Long.MAX/2，
                            // 之后真实阅读记录（now ≈ 1.7e12）会排到它们**下面**，
                            // 表现就是"新读的反而在最底下"。
                            val now = System.currentTimeMillis()
                            val base = (local.minOfOrNull { it.updatedAt } ?: now).coerceAtMost(now) - 1
                            val stamped = fresh.mapIndexed { i, e -> e.copy(updatedAt = base - i) }
                            historyStore.mergeImported(LOCAL_NS, stamped)
                        }
                        val merged = historyStore.all(LOCAL_NS)
                            .map { if (it.aid in localIds) it.copy(source = "local") else it.copy(source = "account") }
                            .sortedByDescending { it.updatedAt }
                        _state.update { it.copy(sources = merged.associate { e -> e.aid to e.source }) }
                        Triple(merged.map { it.toListItem() }, emptyList(), merged.size)
                    }
                    AccountListKind.Tracking -> {
                        // 追更列表是 POST（见 JmPaths.TRACKING_LIST），与上面两个 GET 不同
                        val p = repo.trackingList(page = 1)
                        _state.update { it.copy(sources = emptyMap()) }
                        Triple(p.items, emptyList(), p.total)
                    }
                }
            }
            if (gen != generation) return@launch
            _state.update {
                // 静默刷新失败时保留原有内容，只把错误附在状态里；
                // 若把 items 一起清空，用户看到的就是「刷新一下什么都没了」
                val failed = result.isFailure && it.items.isNotEmpty()
                it.copy(
                    loading = false,
                    items = if (failed) it.items else result.getOrNull()?.first.orEmpty(),
                    folders = if (failed) it.folders else result.getOrNull()?.second.orEmpty(),
                    total = if (failed) it.total else result.getOrNull()?.third ?: 0,
                    exhausted = false,
                    error = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    /**
     * 拉全账号收藏与收藏夹（2.3.4.0）。分页守卫与历史一致：首条 id 重复或本页不足 20 条即停。
     */
    private suspend fun loadAllAccountFavorites(): Pair<List<FavoriteEntry>, List<com.jmnext.data.remote.dto.FavoriteFolder>> {
        val all = LinkedHashMap<String, FavoriteEntry>()
        var folders: List<com.jmnext.data.remote.dto.FavoriteFolder> = emptyList()
        var page = 1
        var lastFirstId: String? = null
        while (page <= 2000) {
            val payload = runCatching {
                repo.favorites(page = page, folderId = _state.value.selectedFolder)
            }.getOrNull() ?: break
            if (page == 1) folders = payload.folderList
            val list = payload.list
            if (list.isEmpty()) break
            val firstId = list.first().id
            if (firstId == lastFirstId) break
            lastFirstId = firstId
            list.forEach { item ->
                all.getOrPut(item.id) {
                    FavoriteEntry(aid = item.id, title = item.name.orEmpty(), cover = item.image, source = "account")
                }
            }
            if (list.size < 20) break
            page++
        }
        return all.values.toList() to folders
    }

    /**
     * 拉全服务端的观看历史（2.3.4.0）。
     *
     * 服务端分页有坑：页号越界会把最后一页重复返回，所以用「首条 id 与上一页相同」判定结束；
     * 另外本机实测超过某一页会 500，失败就停、保留已拿到的部分。
     */
    private suspend fun loadAllAccountHistory(): List<HistoryEntry> {
        val all = LinkedHashMap<String, HistoryEntry>()
        var page = 1
        var lastFirstId: String? = null
        val pageSize = 20
        while (page <= 2000) {
            val payload = runCatching { repo.history(page = page) }.getOrNull() ?: break
            val list = payload.list
            if (list.isEmpty()) break
            val firstId = list.first().id
            if (firstId == lastFirstId) break
            lastFirstId = firstId
            list.forEach { item ->
                all.getOrPut(item.id) {
                    HistoryEntry(aid = item.id, title = item.name.orEmpty(), cover = item.image, source = "account")
                }
            }
            if (list.size < pageSize) break
            page++
        }
        return all.values.toList()
    }

    fun selectFolder(folderId: String) {
        if (_state.value.selectedFolder == folderId) return
        // 换夹时先清空列表，避免旧夹内容停留一瞬造成误读
        _state.update { it.copy(selectedFolder = folderId, items = emptyList(), exhausted = false) }
        load()
    }

    // ------------------------------------------------------------------
    // 收藏夹编辑
    // ------------------------------------------------------------------

    fun createFolder(name: String) = editFolder(type = FOLDER_TYPE_ADD, folderName = name)

    fun renameFolder(folderId: String, name: String) =
        editFolder(type = FOLDER_TYPE_EDIT, folderId = folderId, folderName = name)

    fun deleteFolder(folderId: String) = editFolder(type = FOLDER_TYPE_DEL, folderId = folderId)

    fun moveToFolder(aid: String, folderId: String) =
        editFolder(type = FOLDER_TYPE_MOVE, folderId = folderId, aid = aid)

    /**
     * 收藏夹编辑的统一出口。
     *
     * 四个动作（新建/改名/删除/归类）走的是同一个接口，只是 `type` 不同，
     * 因此这里收敛成一处 —— 也保证「操作完必须刷新」这件事不会被漏掉某一个动作。
     */
    private fun editFolder(
        type: String,
        folderId: String? = null,
        folderName: String? = null,
        aid: String? = null,
    ) {
        viewModelScope.launch {
            val result = runCatching {
                repo.editFavoriteFolder(type, folderId, folderName, aid)
            }
            val message = result.getOrNull()?.msg ?: result.exceptionOrNull()?.message
            _state.update { it.copy(notice = message) }
            // 无论是新建、改名还是归类，收藏夹与列表都可能变化，统一重拉（静默，别让列表跳回顶部）
            load(silent = true)
        }
    }

    /**
     * 取消追更。
     *
     * 服务端的 POST 是**切换**语义，这里只在列表里点「取消」，因此不看返回的文案，
     * 直接按本地的意图把这一行去掉；失败则恢复并提示。
     */
    fun untrack(comicId: String) {
        if (kind != AccountListKind.Tracking) return
        val before = _state.value.items
        _state.update { it.copy(items = it.items.filterNot { c -> c.id == comicId }) }
        viewModelScope.launch {
            val result = runCatching { repo.toggleTracking(comicId) }
            if (result.isFailure) {
                _state.update {
                    it.copy(
                        items = before,
                          noticeRes = R.string.fav_untrack_failed_fmt,
                          noticeArg = result.exceptionOrNull()?.message,
                    )
                }
            }
        }
    }

    /** 删除一条历史。收藏的移除走详情页的收藏按钮（服务端是切换式）。 */
    fun deleteHistory(comicId: String) {
        if (kind != AccountListKind.History) return
        val before = _state.value.items
        _state.update { it.copy(items = it.items.filterNot { c -> c.id == comicId }) }
        viewModelScope.launch {
            val result = runCatching { repo.deleteHistory(comicId) }
            if (result.isSuccess) {
                // 顶栏的「共 N 项」要跟着减：否则删掉一条后数目还挂着旧值，
                // 用户会怀疑是不是没删掉
                _state.update { it.copy(total = (it.total - 1).coerceAtLeast(0)) }
            } else {
                // 失败必须说出来。之前只写进 error，而 error 只在列表为空时才渲染 ——
                // 一条删除失败的表现就只是「那一行又回来了」，没有任何解释
                _state.update {
                    it.copy(
                        items = before,
                        loadMoreError = null,
                          noticeRes = R.string.fav_delete_failed_fmt,
                          noticeArg = result.exceptionOrNull()?.message,
                    )
                }
            }
        }
    }

    /**
     * 加载更多。
     *
     * 失败必须记进 [AccountListUiState.loadMoreError] 而不是 [AccountListUiState.error]：
     * 页脚的自动触发写在「非 loading」分支里，失败时它重新进入组合就会再请求一次 ——
     * 断网时表现为**无休止的重试循环**，界面上一句话都不说。有错误标记后页脚改为可点重试。
     */
    fun loadMore() {
        // 历史在首次加载时已经全量导入本地（见 load()），分页只对收藏/追更有意义。
        // 继续按页拉服务端会把"没有时间字段"的条目追加到列表尾部，破坏按时间倒序。
        if (kind == AccountListKind.History) {
            _state.update { it.copy(exhausted = true) }
            return
        }
        val s = _state.value
        if (s.loading || s.loadingMore || s.items.isEmpty()) return
        if (s.exhausted || s.loadMoreError != null) return
        if (s.total > 0 && s.items.size >= s.total) {
            _state.update { it.copy(exhausted = true) }
            return
        }

        val gen = generation
        _state.update { it.copy(loadingMore = true, loadMoreError = null) }
        viewModelScope.launch {
            val next = page + 1
            val result = runCatching {
                when (kind) {
                    AccountListKind.Favorites ->
                        repo.favorites(page = next, folderId = s.selectedFolder).list
                    AccountListKind.History -> repo.history(page = next).list
                    AccountListKind.Tracking -> repo.trackingList(page = next).items
                }
            }
            // 换过收藏夹或刷新过：这一页属于上一个筛选条件，丢弃；标记照例落下
            if (gen != generation) {
                _state.update { it.copy(loadingMore = false) }
                return@launch
            }
            _state.update { prev ->
                val more = result.getOrDefault(emptyList())
                if (result.isSuccess && more.isNotEmpty()) page = next
                prev.copy(
                    loadingMore = false,
                    // 去重：本地优先的首页可能已包含远端后续页的条目，直接相加会出现重复卡
                    items = if (result.isSuccess) (prev.items + more).distinctBy { it.id } else prev.items,
                    loadMoreError = if (result.isSuccess) null else result.exceptionOrNull()?.message,
                    // 成功但本页为空 = 到底了（服务端不给 total 时的唯一终点信号）
                    exhausted = result.isSuccess && more.isEmpty(),
                )
            }
        }
    }

    /** 续加失败后的重试。 */
    fun retryLoadMore() {
        _state.update { it.copy(loadMoreError = null) }
        loadMore()
    }

    companion object {
        // `favorite_folder` 接口的 type 取值，官方 FolderModal 用到 add/edit/move/del
        const val FOLDER_TYPE_ADD = "add"
        const val FOLDER_TYPE_EDIT = "edit"
        const val FOLDER_TYPE_DEL = "del"
        const val FOLDER_TYPE_MOVE = "move"
    }
}

/**
 * 我的收藏 / 观看历史。
 *
 * 未登录时不请求接口，直接给出登录入口 —— 对未登录用户发一个注定 401 的请求没有意义。
 */
@Composable
fun AccountListScreen(
    kind: AccountListKind,
    onBack: () -> Unit,
    onOpenComic: (ComicTarget) -> Unit,
    onLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val repo = LocalRepository.current
    // 本地历史/收藏存在 app 级（与 readProgress 同一层），所以要从 application 取
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as com.jmnext.JmApp
    val vm: AccountListViewModel = viewModel(
        key = "account-list-${kind.name}",
        factory = viewModelFactory { initializer { AccountListViewModel(repo, kind, app.historyStore, app.favoriteStore, { com.jmnext.data.prefs.LOCAL_NAMESPACE }) } },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val c = JmTheme.colors

    var dialog by remember { mutableStateOf<FolderDialog>(FolderDialog.None) }
    // 2.3.4.0：收藏/历史列表内搜索（纯本地过滤，不发请求）
    var query by remember { mutableStateOf("") }
    val isFavorites = kind == AccountListKind.Favorites

    // 进入与返回本页时都重新拉取（含从详情页取消收藏后返回的情形）。
    // 静默刷新：保留列表与滚动位置，只是把数据换新。
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.load(silent = true) }

    // 操作结果只提示一次
    LaunchedEffect(state.notice) {
        if (state.notice != null) {
            kotlinx.coroutines.delay(2500)
            vm.consumeNotice()
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        GlassTopBar(
            title = stringResource(kind.titleRes),
            subtitle = when {
                !state.loggedIn -> null
                kind.limit != null -> "${state.items.size} / ${kind.limit}"
                state.total > 0 -> stringResource(R.string.list_total_fmt, state.total)
                else -> null
            },
            navigation = {
                JmIconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.list_back),
                        tint = c.accent,
                    )
                }
            },
            actions = {
                if (isFavorites && state.loggedIn) {
                    JmIconButton(onClick = { dialog = FolderDialog.Manage }) {
                        Icon(
                            imageVector = Icons.Filled.Folder,
                            contentDescription = stringResource(R.string.list_manage_folders),
                            tint = c.accent,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            },
        )

        if (state.items.isNotEmpty()) {
            JmTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(R.string.search_placeholder),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.lg, vertical = Spacing.xs),
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        JmIconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = null, tint = c.textTertiary)
                        }
                    }
                },
            )
        }

        val noticeText = state.noticeRes?.let { id ->
            val arg = state.noticeArg
            if (arg.isNullOrEmpty()) stringResource(id) else stringResource(id, arg)
        } ?: state.notice
        noticeText?.let { notice ->
            Text(
                text = notice,
                style = MaterialTheme.typography.bodyMedium,
                color = c.text,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
            )
        }

        when {
            // 只有追更列表完全依赖服务端：未登录时确实没有内容可显示。
            // 收藏与历史改走本地库，未登录也能看（见 load()）。
            !state.loggedIn && kind == AccountListKind.Tracking -> MessageState(
                title = stringResource(R.string.list_need_login),
                description = stringResource(R.string.list_login_desc_fmt, stringResource(kind.titleRes)),
                icon = kind.icon,
                onRetry = onLogin,
            )

            // 有内容就不整屏转圈：让列表留在组合里，滚动位置才不会被注销
            state.loading && state.items.isEmpty() -> LoadingBox()

            state.error != null && state.items.isEmpty() ->
                ErrorBox(message = state.error.orEmpty(), onRetry = { vm.load() })

            else -> {
                if (isFavorites && state.folders.isNotEmpty()) {
                    FolderRow(
                        folders = state.folders,
                        selected = state.selectedFolder,
                        onSelect = { vm.selectFolder(it) },
                    )
                }

                if (state.items.isEmpty()) {
                    MessageState(title = stringResource(kind.emptyHintRes), icon = kind.icon)
                } else {
                    // HyperOS 分组列表（2.4.0）：整块一块玻璃，行与行之间用分隔线，
                    // 不再"每一项一张卡"——那样一屏能叠出十几层阴影。
                    GlassSurface(
            cornerRadius = com.jmnext.ui.theme.Radius.lg,modifier = Modifier.fillMaxSize(), level = GlassLevel.Card) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = Spacing.md,
                            end = Spacing.md,
                            bottom = Spacing.xxl,
                        ),
                    ) {
                        val visible = if (query.isBlank()) {
                            state.items
                        } else {
                            state.items.filter { it.name?.contains(query.trim(), ignoreCase = true) == true }
                        }
                        items(visible, key = { it.id }) { comic ->
                            val cover = repo.coverUrl(comic)
                            Box(Modifier.fillMaxWidth().jmAnimateItem(this)) {
                                ComicRow(
                                    item = comic,
                                    coverUrl = cover,
                                    grouped = true,
                                    onClick = {
                                        onOpenComic(
                                            ComicTarget(comic.id, cover, comic.name.orEmpty())
                                        )
                                    },
                                    onLongClick = com.jmnext.ui.rememberComicLongPress(comic),
                                    // 来源标注：本地条目会一直保留（换号/退登后仍在），
                                    // 账号条目只是登录后补充进来的，两者要能分辨
                                    badge = if (state.sources[comic.id] == "local") {
                                        stringResource(R.string.list_source_local)
                                    } else {
                                        null
                                    },
                                    trailing = if (kind == AccountListKind.Tracking) {
                                        {
                                            JmIconButton(onClick = { vm.untrack(comic.id) }) {
                                                Icon(
                                                    imageVector = Icons.Filled.NotificationsOff,
                                                    contentDescription = stringResource(R.string.list_untrack),
                                                    tint = c.textTertiary,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        }
                                    } else if (isFavorites) {
                                        {
                                            JmIconButton(
                                                onClick = { dialog = FolderDialog.Move(comic.id) },
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.DriveFileMove,
                                                    contentDescription = stringResource(R.string.list_move_to_folder),
                                                    tint = c.textTertiary,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        }
                                    } else {
                                        {
                                            JmIconButton(onClick = { vm.deleteHistory(comic.id) }) {
                                                Icon(
                                                    imageVector = Icons.Filled.DeleteOutline,
                                                    contentDescription = stringResource(R.string.list_delete_history),
                                                    tint = c.textTertiary,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        }
                                    },
                                )
                            }
                        }
                        item(key = "footer") {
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
        }
    }

    // ---- 收藏夹相关对话框 ----
    when (val current = dialog) {
        FolderDialog.None -> Unit

        FolderDialog.Manage -> ManageFoldersDialog(
            folders = state.folders,
            onDismiss = { dialog = FolderDialog.None },
            onCreate = { dialog = FolderDialog.Create },
            onRename = { dialog = FolderDialog.Rename(it) },
            onDelete = { dialog = FolderDialog.Delete(it) },
        )

        FolderDialog.Create -> FolderNameDialog(
            title = stringResource(R.string.folder_new),
            initialName = "",
            onDismiss = { dialog = FolderDialog.None },
            onConfirm = { name ->
                vm.createFolder(name)
                dialog = FolderDialog.None
            },
        )

        is FolderDialog.Rename -> FolderNameDialog(
            title = stringResource(R.string.folder_rename),
            initialName = current.folder.name.orEmpty(),
            onDismiss = { dialog = FolderDialog.None },
            onConfirm = { name ->
                vm.renameFolder(current.folder.folderId, name)
                dialog = FolderDialog.None
            },
        )

        is FolderDialog.Delete -> FolderDeleteDialog(
            folder = current.folder,
            onDismiss = { dialog = FolderDialog.None },
            onConfirm = {
                vm.deleteFolder(current.folder.folderId)
                dialog = FolderDialog.None
            },
        )

        is FolderDialog.Move -> FolderPickerDialog(
            title = stringResource(R.string.folder_move_title),
            folders = state.folders,
            onDismiss = { dialog = FolderDialog.None },
            onPick = { folder ->
                vm.moveToFolder(current.comicId, folder.folderId)
                dialog = FolderDialog.None
            },
        )
    }
}

@Composable
private fun FolderRow(
    folders: List<FavoriteFolder>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    val c = JmTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.folder_new),
            style = MaterialTheme.typography.labelSmall,
            color = c.textTertiary,
            modifier = Modifier.padding(start = Spacing.lg, end = Spacing.sm),
        )
          val allFolders = listOf(FavoriteFolder("", stringResource(R.string.folder_all))) + folders
        LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            items(allFolders) { folder ->
                FilterChip(
                    selected = selected == folder.folderId,
                    onClick = { onSelect(folder.folderId) },
                    label = {
                        Text(
                            folder.name ?: folder.folderId,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    },
                )
            }
        }
    }
}

/** 本地历史 → UI 列表项。与 `ListItem` 的服务端映射保持同一套字段语义。 */
private fun HistoryEntry.toListItem(): ListItem = ListItem(
    id = aid,
    name = title.ifBlank { null },
    image = cover,
)

/** 本地收藏 → UI 列表项。本地记录必然处于"已收藏"，所以 isFavorite 固定 true。 */
private fun FavoriteEntry.toListItem(): ListItem = ListItem(
    id = aid,
    name = title.ifBlank { null },
    image = cover,
    isFavorite = true,
)
