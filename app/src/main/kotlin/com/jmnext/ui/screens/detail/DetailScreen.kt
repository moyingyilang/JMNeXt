package com.jmnext.ui.screens.detail
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.stringResource
import com.jmnext.R
import com.jmnext.data.prefs.FavoriteEntry
import com.jmnext.data.prefs.FavoriteStore

import com.jmnext.data.prefs.SharedPrefsKeyValueStore
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.jmnext.icons.filled.Bookmark
import com.jmnext.icons.filled.BookmarkAdd
import androidx.compose.foundation.combinedClickable
import com.jmnext.icons.filled.Block
import com.jmnext.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import com.jmnext.icons.filled.BookmarkBorder
import com.jmnext.icons.filled.Download
import com.jmnext.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import com.jmnext.icons.filled.NotificationsActive
import com.jmnext.icons.filled.NotificationsNone
import com.jmnext.icons.filled.ChatBubbleOutline
import com.jmnext.icons.filled.ChevronLeft
import com.jmnext.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil3.compose.AsyncImage
import com.jmnext.ui.ComicTarget
import com.jmnext.ui.jmSharedElement
import com.jmnext.ui.jmComicSharedKey
import com.jmnext.data.JmRepository
import com.jmnext.data.trackedOrFalse
import com.jmnext.data.prefs.ReadProgressStore
import com.jmnext.data.remote.dto.AlbumDetail
import com.jmnext.data.remote.dto.FavoriteFolder
import com.jmnext.data.remote.dto.ListItem
import com.jmnext.data.remote.dto.SeriesItem
import com.jmnext.ui.LocalRepository
import com.jmnext.ui.components.CategoryChip
import com.jmnext.ui.components.ComicCard
import com.jmnext.ui.components.ErrorBox
import com.jmnext.ui.components.GlassLevel
import com.jmnext.ui.components.GlassSurface
import com.jmnext.ui.components.GlassTopBar
import com.jmnext.ui.screens.favorites.FolderPickerDialog
import com.jmnext.ui.components.LoadingBox
import com.jmnext.ui.components.jmPressScale
import com.jmnext.ui.theme.jmShape
import com.jmnext.ui.theme.JmTheme
import com.jmnext.ui.theme.Radius
import com.jmnext.ui.plainText
import com.jmnext.ui.screens.tags.TagPickerDialog
import com.jmnext.ui.theme.Spacing
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.jmnext.ui.components.JmIconButton
import com.jmnext.ui.components.JmTextButton

data class DetailUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val detail: AlbumDetail? = null,
    /** 相关推荐：优先按当前角色/IP 搜索，失败或无结果时回退服务端 related_list。 */
    val relatedItems: List<ListItem> = emptyList(),
    val togglingFavorite: Boolean = false,
    /** 收藏操作的结果提示，展示一次后由界面清除。 */
    val favoriteNotice: String? = null,
    /**
     * 收藏成功后展示的收藏夹选择器。
     * 官方在这个时机弹出归类对话框（`FETCH_ADD_FAVORITE_THUNK` 返回 add/move/edit 后
     * 会把 `dialogOpen.folder` 置为 true），这里保持一致。
     */
    val folderPickerVisible: Boolean = false,
    val folders: List<FavoriteFolder> = emptyList(),
    /** 阅读入口。为空只表示详情还没加载出来。 */
    val readEntry: ReadEntry? = null,
    /**
     * 是否已追更。
     *
     * 与收藏不同，这个状态**没有随详情一起下发**，得单独问一次
     * （`album_sertracking?id=`，且要登录才有意义）。
     */
    val tracked: Boolean = false,
    /** 追更 / 下载 / 标签收藏的结果提示。 */
    val actionNotice: String? = null,
    @StringRes val actionNoticeRes: Int? = null,
    /** 配合 actionNoticeRes 的占位参数（标签名、作者名）。 */
    val actionNoticeArg: String? = null,
    /** 第二个占位参数（下载提示里的文件大小）。 */
    val actionNoticeArg2: String? = null,
    /** 标签收藏选择器是否打开。 */
    val tagPickerVisible: Boolean = false,
    /** 屏蔽命中情况：非空表示这部作品含被屏蔽的标签 / 作者。 */
    val blockedTags: List<String> = emptyList(),
    val blockedAuthor: Boolean = false,
    /** 本子号（作品 id）是否在屏蔽名单里。列表接口带 id，所以这条屏蔽是同步生效的。 */
    val blockedWork: Boolean = false,
    /** 点赞动作的结果提示。 */
    val likeNotice: String? = null,
    @StringRes val likeNoticeRes: Int? = null,
)

/**
 * 详情页的阅读入口。
 *
 * 三种作品形态都要能读，这是关键：
 *  - 多章节：有本地进度就续读，否则从第一话开始
 *  - 单章节：`series` 只有一项，等价于「从头开始」
 *  - **无章节**：`series` 是空数组，此时**用作品 id 本身调 `comic_read`**
 *    （实测：`comic_read?id=<作品id>` 正常返回图片列表）
 *
 * 之前只从 `series` 里找章节、且要求本地有进度才显示按钮，
 * 结果无章节的作品**没有任何入口能开始阅读**。
 */
data class ReadEntry(
    val chapterId: String,
    /** true 表示续读（本地有进度），false 表示从头开始。 */
    val isResume: Boolean,
    /** 在目录中的序号；0 表示该作品没有目录。 */
    val index: Int,
) {
    val labelRes: Int
        get() = when {
            isResume && index > 0 -> com.jmnext.R.string.detail_resume_fmt
            index > 0 -> com.jmnext.R.string.detail_start_fmt
            else -> com.jmnext.R.string.detail_start
        }
}

/** 紧随初始加载之后的那次 `ON_RESUME` 刷新被吞掉的窗口（毫秒）。 */
private const val REFRESH_DEBOUNCE_MS = 1_500L

/** 本地库命名空间：未登录收藏也写这里，换号/退登后保留。 */
private const val LOCAL_NS = com.jmnext.data.prefs.LOCAL_NAMESPACE

class DetailViewModel(
    private val repo: JmRepository,
    private val readProgress: ReadProgressStore,
    private val comicId: String,
    /** 本地收藏：成功响应后落库，断网时"我的收藏"仍可见。 */
    private val favoriteStore: FavoriteStore,
    private val namespace: () -> String,
    /** 标签采集（2.5.0）；未开启时 record 内部直接返回。 */
    private val tagHarvest: com.jmnext.data.tags.TagHarvestStore? = null,
) : ViewModel() {

    private val _state = MutableStateFlow(DetailUiState())
    val state: StateFlow<DetailUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() = fetch(showLoading = true)

    /**
     * 静默刷新。
     *
     * 与 [load] 的差别是**不把 loading 置为 true**：从阅读页或收藏列表返回时，
     * 页面需要的是「校正已有状态」（例如收藏标记可能已在别处被改掉），
     * 而不是重来一次。若置 loading，`state.detail` 会短暂为 null，
     * 内容区会闪成加载态，章节目录的分页位置也会随之丢失。
     *
     * 同样地，**刷新失败也不能把已有内容清掉**：那次请求只是为了核对收藏标记，
     * 网络抖一下就整页变成「加载失败」，用户连自己在看哪一话都找不回来了。
     */
    fun refresh() {
        // 刚刚才拉过就不要再拉一次。首次打开详情页时 `ON_RESUME` 会在
        // **初始请求已经返回之后**才派发（实测间隔约 0.5 秒，因为导航转场先结束），
        // 于是「打开一次 = 两次 album」，第二次纯粹是浪费；
        // 从阅读页返回这类真正的重新进入间隔远大于这个窗口，不受影响。
        val since = System.currentTimeMillis() - lastFetchAt
        if (lastFetchAt > 0 && since < REFRESH_DEBOUNCE_MS) return
        if (_state.value.detail == null) load() else fetch(showLoading = false)
    }

    /** 是否已有一次加载在飞。 */
    private var inFlight = false

    /** 上一次请求**完成**的时刻，用于吃掉紧随其后的那次 `ON_RESUME` 刷新。 */
    private var lastFetchAt = 0L

    private fun fetch(showLoading: Boolean) {
        // `LifecycleEventEffect(ON_RESUME)` 在首次组合时就会立刻派发一次事件，
        // 若那次事件正好落在请求在飞期间，这道闸门会把它挡掉
        if (inFlight) return
        inFlight = true
        if (showLoading) {
            _state.update { it.copy(loading = true, error = null) }
        }
        viewModelScope.launch {
            // 硬超时：主机发现 + 详情请求在弱网/服务端抽风时可能长时间没有结果，
            // 界面就只剩一个转圈。20 秒还没回来当失败处理，至少能让用户看到「重试」。
            val result = runCatching {
                kotlinx.coroutines.withTimeout(20_000) {
                    repo.bootstrap()
                    repo.album(comicId)
                }
            }
            inFlight = false
            lastFetchAt = System.currentTimeMillis()
            val fresh = result.getOrNull()

            _state.update { prev ->
                // 失败时保留上一次的内容与阅读入口，且只在「什么都没有」时报错
                val detail = fresh ?: prev.detail
                val series = fresh?.series.orEmpty()

                // 仅当记录的那一话仍存在于目录里才算「续读」：目录会随作品改版变化，
                // 指向一个不存在的章节会让用户点一下就报错
                val saved = readProgress.lastChapterId(comicId)
                    ?.takeIf { id -> series.any { it.id == id } }

                val entry = when {
                    fresh == null -> prev.readEntry
                    // 读到第一话时不叫「继续」，与从头开始没有区别
                    saved != null && saved != series.firstOrNull()?.id ->
                        ReadEntry(saved, isResume = true, index = series.indexOfFirst { it.id == saved } + 1)
                    series.isNotEmpty() ->
                        ReadEntry(series.first().id, isResume = false, index = 1)
                    else ->
                        // 无章节作品：作品 id 自身就是可读单元
                        ReadEntry(comicId, isResume = false, index = 0)
                }

                prev.copy(
                    loading = false,
                    detail = detail,
                    relatedItems = if (fresh != null) fresh.relatedList else prev.relatedItems,
                    readEntry = entry,
                    error = if (detail == null) {
                        com.jmnext.data.remote.userFacingErrorText(result.exceptionOrNull())
                    } else {
                        null
                    },
                )
            }
            // 标签采集：用户真实打开详情时标签本来就是现成的，不额外请求
            if (fresh != null) tagHarvest?.record(fresh.id, fresh.tags)
            if (fresh != null) refreshRelated(fresh)
            // 追更状态要单独问一次（详情里没有这个字段），未登录时不必问
            if (fresh != null && repo.auth.isLoggedIn) refreshTracking()
            // 屏蔽命中：作品自带的标签与作者对上本地屏蔽名单时，页面顶部给出提示
            if (fresh != null) {
                val r = repo.blockStore?.snapshot()
                _state.update {
                    it.copy(
                        blockedTags = r?.hitsTags(fresh).orEmpty(),
                        blockedAuthor = r?.hitsAuthor(fresh) == true,
                        blockedWork = r?.blocksWork(fresh.id) == true,
                    )
                }
            }
        }
    }

    /**
     * 相关推荐：按当前作品的角色（actors）和 IP/作品（works）去搜索。
     *
     * 官方 related_list 只是固定推荐；这里优先展示同一角色/同一 IP 的作品，
     * 结果为空时保留服务端原列表作为兜底。最多两个角色、两个 IP，避免详情页发太多请求。
     */
    private fun refreshRelated(detail: AlbumDetail) {
        val queries = buildList {
            detail.actors.take(2).forEach { add("character" to it) }
            detail.works.take(2).forEach { add("work" to it) }
        }
        if (queries.isEmpty()) return
        viewModelScope.launch {
            val fetched = runCatching {
                coroutineScope {
                    queries.map { (type, q) ->
                        async {
                            runCatching { repo.search(q, page = 1, type = type).page.items }
                                .getOrDefault(emptyList())
                        }
                    }.awaitAll()
                }
            }.getOrDefault(emptyList()).flatten()
                .filter { it.id != detail.id }
                .distinctBy { it.id }
                .take(12)
            if (fetched.isEmpty()) return@launch
            _state.update { state ->
                if (state.detail?.id == detail.id) state.copy(relatedItems = fetched) else state
            }
        }
    }

    /**
     * 查询追更状态。
     *
     * 失败就保持「未追更」而不提示：这只是页面上的一个标记，
     * 为它弹错误反而会让人以为详情页出了问题。
     */
    private fun refreshTracking() {
        viewModelScope.launch {
            val tracked = runCatching { repo.isTracked(comicId) }.getOrDefault(false)
            _state.update { it.copy(tracked = tracked) }
        }
    }

    /**
     * 切换追更。
     *
     * 与收藏同一套路：**同一个 POST 既是追更也是取关**，结果以服务端返回的文案为准，
     * 界面状态跟着服务端走而不是本地取反。
     */
    fun toggleTracking(onNeedLogin: (Int) -> Unit) {
        if (!repo.auth.isLoggedIn) {
            onNeedLogin(R.string.login_reason_track)
            return
        }
        viewModelScope.launch {
            val result = runCatching { repo.toggleTracking(comicId) }
            val action = result.getOrNull()
            val ok = result.isSuccess && (action == null || action.isOk)
            val message = action?.msg
            _state.update {
                it.copy(
                    // **不乐观翻转**：这个接口返回的就是一句人话（「已追踪!」/「已取消追踪!」），
                    // 拿它当权威最稳。原先按「本地取反」写，一旦本地状态与服务器不一致
                    // （比如状态查询不可靠时），界面就会显示成与实际相反的状态。
                    tracked = if (ok && message != null) message.trackedOrFalse() else it.tracked,
                    actionNotice = message ?: result.exceptionOrNull()?.message,
                    actionNoticeRes = if (message == null && result.exceptionOrNull() == null) {
                        if (ok) R.string.detail_track_updated else R.string.detail_track_failed
                    } else null,
                )
            }
        }
    }

    /** 打开 / 关闭标签收藏选择器。 */
    fun setTagPicker(visible: Boolean) = _state.update { it.copy(tagPickerVisible = visible) }

    /**
     * 把选中的标签加进收藏（一次提交一串，与官方一致）。
     *
     * 未登录时先引导登录：这个接口要凭证，直接发只会拿回 401 ——
     * 与点赞/收藏/追更保持一致，不让用户白点一次。
     */
    fun favoriteTags(tags: List<String>, onNeedLogin: (Int) -> Unit) {
        if (tags.isEmpty()) {
            setTagPicker(false)
            return
        }
        if (!repo.auth.isLoggedIn) {
            setTagPicker(false)
            onNeedLogin(R.string.login_reason_fav_tags)
            return
        }
        viewModelScope.launch {
            val result = runCatching { repo.updateFavoriteTags("add", tags) }
            val action = result.getOrNull()
            _state.update {
                it.copy(
                    tagPickerVisible = false,
                    actionNoticeRes = R.string.detail_fav_tags_done_fmt,
                )
            }
        }
    }

    /**
     * 取整部作品的下载链接。
     *
     * 需要登录，而且**失败不是 401**：实测未登录时是 HTTP 200 + `{"status":"0","msg":"請先登入"}`，
     * 所以判断落在 `status` 上；把这种响应当成功会给出一个空链接。
     */
    fun requestDownload(onNeedLogin: (Int) -> Unit, onReady: (String, String) -> Unit) {
        if (!repo.auth.isLoggedIn) {
            onNeedLogin(R.string.login_reason_download)
            return
        }
        viewModelScope.launch {
            val result = runCatching { repo.albumDownload(comicId) }
            val payload = result.getOrNull()
            when {
                result.isFailure -> _state.update {
                    it.copy(
                        actionNoticeRes = R.string.detail_dl_failed_fmt,
                        actionNotice = com.jmnext.data.remote.userFacingErrorText(result.exceptionOrNull()),
                    )
                }

                payload == null || !payload.isOk -> _state.update {
                    it.copy(actionNotice = payload?.msg, actionNoticeRes = if (payload?.msg == null) R.string.detail_cannot_download else null)
                }

                else -> {
                    val title = payload.title?.takeIf { it.isNotBlank() }
                    val size = payload.fileSize?.takeIf { it.isNotBlank() }
                    _state.update {
                        it.copy(
                            actionNotice = null,
                            actionNoticeRes = when {
                                title == null -> R.string.detail_download_started
                                size == null -> R.string.detail_download_started_with_title
                                else -> R.string.detail_download_started_with_size
                            },
                            actionNoticeArg = title,
                            actionNoticeArg2 = size,
                        )
                    }
                    onReady(payload.downloadUrl.orEmpty(), payload.title.orEmpty())
                }
            }
        }
    }

    fun consumeActionNotice() = _state.update { it.copy(actionNotice = null) }

    /**
     * 屏蔽一个标签 / 一个关键词（作者）。
     *
     * 加入名单后**当场把提示状态也更新掉**，不必等下一次进详情页 ——
     * 用户点了「屏蔽」却看不到任何变化，会以为没生效。
     */
    fun blockTag(tag: String) {
        repo.blockStore?.addTag(tag)
        _state.update {
            it.copy(
                blockedTags = (it.blockedTags + tag).distinct(),
                actionNotice = null,
                  actionNoticeRes = R.string.detail_blocked_tag_fmt, actionNoticeArg = tag,
            )
        }
    }

    fun blockAuthor(author: String) {
        repo.blockStore?.addWord(author)
        _state.update { it.copy(blockedAuthor = true, actionNotice = null, actionNoticeRes = R.string.detail_blocked_author_fmt, actionNoticeArg = author) }
    }

    /** 取消屏蔽（从提示条上点「不再屏蔽」）。 */
    fun unblockTag(tag: String) {
        repo.blockStore?.removeTag(tag)
        _state.update {
            it.copy(
                blockedTags = it.blockedTags - tag,
                actionNotice = null,
                  actionNoticeRes = R.string.detail_unblocked_tag_fmt, actionNoticeArg = tag,
            )
        }
    }

    /** 屏蔽当前作品（按本子号）。与标签屏蔽同一套名单，只是按 id 精确匹配。 */
    fun blockWork() {
        val id = _state.value.detail?.id ?: return
        repo.blockStore?.addWork(id)
        _state.update {
            it.copy(
                blockedWork = true,
                actionNotice = null,
                actionNoticeRes = R.string.detail_blocked_work_row,
            )
        }
    }

    fun unblockWork() {
        val id = _state.value.detail?.id ?: return
        repo.blockStore?.removeWork(id)
        _state.update {
            it.copy(
                blockedWork = false,
                actionNotice = null,
                actionNoticeRes = R.string.detail_unblocked_tag_fmt,
                actionNoticeArg = id,
            )
        }
    }

    fun unblockAuthor() {
        val authors = _state.value.detail?.author.orEmpty()
        // 跨模块的公开属性不能智能转换，先取到局部变量
        val store = repo.blockStore
        val rules = store?.snapshot()
        authors.forEach { author ->
            rules?.words?.firstOrNull { author.contains(it, ignoreCase = true) }
                ?.let { store.removeWord(it) }
        }
        _state.update { it.copy(blockedAuthor = false, actionNotice = null, actionNoticeRes = R.string.detail_unblocked_author) }
    }

    fun consumeFavoriteNotice() = _state.update { it.copy(favoriteNotice = null) }

    fun consumeLikeNotice() = _state.update { it.copy(likeNotice = null) }

    /**
     * 点赞。
     *
     * 服务端允许匿名点赞，但官方仍要求登录后才可点（未登录时提示去登录），这里保持一致：
     * 匿名点赞无法撤回也无法与账号关联，对用户没有实际价值。
     *
     * 点赞数是服务端计数，这里只做**乐观 +1**，不做本地持久化 ——
     * 真正的口径以服务端为准，下次拉详情会被纠正。
     */
    fun like(onNeedLogin: (Int) -> Unit) {
        if (!repo.auth.isLoggedIn) {
            // 直接把「为什么」交给调用方显示：只说「去登录」而不说原因，
            // 用户不知道这次点击是没生效还是等登录后会自动补上
            onNeedLogin(R.string.login_reason_like)
            return
        }
        val detail = _state.value.detail ?: return
        if (detail.liked) {
            _state.update { it.copy(likeNoticeRes = R.string.detail_liked_already) }
            return
        }
        viewModelScope.launch {
            val result = runCatching { repo.like(comicId) }
            val action = result.getOrNull()
            val ok = action?.isOk == true
            _state.update { prev ->
                prev.copy(
                    likeNotice = action?.msg ?: result.exceptionOrNull()?.message,
                    detail = if (ok) {
                        prev.detail?.copy(liked = true, likes = prev.detail.likes + 1)
                    } else {
                        prev.detail
                    },
                )
            }
        }
    }

    fun dismissFolderPicker() = _state.update { it.copy(folderPickerVisible = false) }

    /** 把当前作品移入指定收藏夹。 */
    fun moveToFolder(folderId: String) {
        _state.update { it.copy(folderPickerVisible = false) }
        viewModelScope.launch {
            val result = runCatching { repo.editFavoriteFolder("move", folderId = folderId, aid = comicId) }
            _state.update {
                it.copy(favoriteNotice = result.getOrNull()?.msg ?: result.exceptionOrNull()?.message)
            }
        }
    }

    /**
     * 切换收藏。
     *
     * 未登录时不发请求，直接把用户引到登录页 —— 服务端必然拒绝，
     * 让用户看着按钮转一圈再报错是更差的体验。
     *
     * 收藏结果以服务端返回的 `type` 为准（`remove` 即已取消，`add`/`move`/`edit` 即已收藏），
     * 而不是本地取反：这样即使本地状态早已过时（例如在别处操作过），界面也会被纠正回真实状态。
     */
    fun toggleFavorite(onNeedLogin: (Int) -> Unit) {
        if (_state.value.togglingFavorite) return
        if (!repo.auth.isLoggedIn) {
            // 未登录也能收藏：写本地库（命名空间固定 `local`）。这是 issue #17 的反馈点——
            // 原来未登录直接跳登录页，等于「这功能对没账号的人不存在」。
            // 本地条目在换号、退登后都保留，登录后与账号收藏并集展示（本地优先）。
            val entry = com.jmnext.data.prefs.FavoriteEntry(
                aid = comicId,
                title = _state.value.detail?.name.orEmpty(),
                cover = null,
                source = "local",
            )
            val nowFavorite = favoriteStore.toggle(LOCAL_NS, entry)
            _state.update {
                it.copy(
                    detail = it.detail?.copy(isFavorite = nowFavorite),
                    favoriteNotice = null,
                )
            }
            return
        }
        _state.update { it.copy(togglingFavorite = true) }
        viewModelScope.launch {
            val result = runCatching { repo.toggleFavorite(comicId) }
            val action = result.getOrNull()
            val becameFavorite = when (action?.type) {
                "remove" -> false
                "add", "move", "edit" -> true
                else -> _state.value.detail?.isFavorite ?: false
            }
            // 本地落库：**始终写 local 命名空间**，这样用户自己的收藏不随账号切换消失；
            // 服务端那一步只是同步，本地才是权威（合并时本地优先）。
            when (action?.type) {
                "add", "move", "edit" -> favoriteStore.add(
                    LOCAL_NS,
                    com.jmnext.data.prefs.FavoriteEntry(
                        aid = comicId,
                        title = _state.value.detail?.name.orEmpty(),
                        source = "local",
                    ),
                )
                "remove" -> favoriteStore.removeAid(LOCAL_NS, comicId)
                else -> Unit
            }
            // 只有「刚收藏/移动」才引导归类；取消收藏时弹选择器毫无意义
            val shouldOfferFolder = action != null && action.type in setOf("add", "move", "edit")
            val folders = if (shouldOfferFolder) {
                runCatching { repo.favorites(page = 1).folderList }.getOrDefault(emptyList())
            } else {
                emptyList()
            }

            _state.update { prev ->
                prev.copy(
                    togglingFavorite = false,
                    detail = prev.detail?.copy(isFavorite = becameFavorite),
                    favoriteNotice = action?.msg ?: result.exceptionOrNull()?.message,
                    // 没有收藏夹时不弹空对话框，否则用户只会看到一个「关闭」按钮
                    folderPickerVisible = shouldOfferFolder && folders.isNotEmpty(),
                    folders = folders,
                )
            }
        }
    }
}

/**
 * 漫画详情。
 *
 * 章节目录**每 10 章一页**，与源码 `Detail.tsx` 的 `chunkSize = 10` 保持一致：
 * 长篇动辄数百话，一次性铺开会难以定位。
 */
@Composable
fun DetailScreen(
    comicId: String,
    onBack: () -> Unit,
    onOpenComic: (ComicTarget) -> Unit,
    onReadChapter: (String) -> Unit,
    onOpenTag: (String) -> Unit,
    onNeedLogin: (Int) -> Unit,
    onOpenComments: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * 列表侧一起带过来的封面地址。
     *
     * 它是**共享元素的目标矩形**：详情页的封面以前要等 `album` 返回之后才存在，
     * 动画开始时找不到"触发后的位置"，只走了前半段。有了它，第一帧就能把封面
     * 画在最终位置上（见 [DetailHeader]）。
     */
    initialCoverUrl: String = "",
    /** 列表侧一起带过来的标题：加载中先用它，顶栏不会先显示"作品详情"再跳一下。 */
    initialTitle: String = "",
) {
    val repo = LocalRepository.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val context = androidx.compose.ui.platform.LocalContext.current
    // 分享链接的站点域名来自 `setting` 的 main_web_host：官方就是用它拼分享地址，
    // 写死某个域名会因为镜像换域名而失效。取不到时按钮不显示，而不是给一个假链接。
    var webHost by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        webHost = runCatching { repo.settings().mainWebHost }.getOrNull()
            ?.trim()?.trimEnd('/')?.takeIf { it.isNotBlank() }
    }

    /**
     * 拿到下载地址后交给**系统下载器**（DownloadManager）。
     *
     * 不自己写下载：系统那个天然支持后台、断点续传、通知栏进度，而且存到公共下载目录
     * 不需要任何存储权限。这里只负责把 URL 与文件名交出去。
     */
    val downloadPrefs = remember(context) {
        com.jmnext.data.prefs.AppPrefs(
            com.jmnext.data.prefs.SharedPrefsKeyValueStore(context, "jm_prefs"),
        )
    }
    val onDownloadReady: (String, String) -> Unit = { url, title ->
        // 二选一（2.4.0）：内置下载器要应用内队列与进度；系统下载器省事但看不到进度
        if (downloadPrefs.downloadEngine == "builtin") {
            val appContext = context.applicationContext as com.jmnext.JmApp
            appContext.downloader.enqueue(comicId, title, url)
            com.jmnext.ui.Notices.success("已加入内置下载队列")
        } else {
        runCatching {
            val fileName = title.ifBlank { "jmcomic-$comicId" }
                .replace(Regex("""[/\\:*?"<>|]"""), "_")
                .take(80)
            val request = android.app.DownloadManager.Request(android.net.Uri.parse(url))
                .setTitle(fileName)
                .setNotificationVisibility(
                    android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                )
                .setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS, fileName)
            val manager = context.getSystemService(android.content.Context.DOWNLOAD_SERVICE)
                as android.app.DownloadManager
            manager.enqueue(request)
        }.onFailure {
            // 系统下载器不可用（极少数定制系统）时退回浏览器，至少让用户能拿到文件
            runCatching {
                context.startActivity(
                    android.content.Intent(
                        android.content.Intent.ACTION_VIEW,
                        android.net.Uri.parse(url),
                    )
                )
            }
        }
        }
    }
    val readProgress = remember(context) { ReadProgressStore(SharedPrefsKeyValueStore(context, "jm_read_progress")) }
    // 本地收藏存在 app 级（与 readProgress 同层）
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as com.jmnext.JmApp
    val vm: DetailViewModel = viewModel(
        key = "detail-$comicId",
        factory = viewModelFactory { initializer { DetailViewModel(repo, readProgress, comicId, app.favoriteStore, { com.jmnext.data.prefs.LOCAL_NAMESPACE }, app.tagHarvest) } },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    // 标签采集的"立即上传"：每次详情加载后触发一次，内部按 30 分钟节流
    androidx.compose.runtime.LaunchedEffect(state.detail?.id) {
        if (state.detail != null) {
            com.jmnext.data.tags.TagUploadScheduler.maybeImmediate(context)
        }
    }
    val c = JmTheme.colors

    // 收藏结果的提示展示一次即可，避免切走再回来还挂着
    LaunchedEffect(state.favoriteNotice) {
        if (state.favoriteNotice != null) {
            kotlinx.coroutines.delay(2500)
            vm.consumeFavoriteNotice()
        }
    }
    // 回到本页时静默校正一次：收藏状态可能在收藏列表里被改过
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refresh() }

    LaunchedEffect(state.likeNotice) {
        if (state.likeNotice != null) {
            kotlinx.coroutines.delay(2500)
            vm.consumeLikeNotice()
        }
    }

    // 退出时整页跟着页面的横向滑移一起走（含标题、作者、标签、章节、按钮）；
    // 封面另外走共享元素，沿自己的矩形飞回列表。之前那个"本页内容瞬隐、只有封面动"
    // 的特例（jmVanishWhenLeaving）随整页缩放一起删掉了。
    Column(modifier = modifier.fillMaxSize()) {
        GlassTopBar(
            title = state.detail?.name?.takeIf { it.isNotBlank() }
                ?: initialTitle.ifBlank { stringResource(R.string.detail_title_placeholder) },
            navigation = {
                JmIconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.detail_back),
                        tint = c.accent,
                    )
                }
            },
            actions = {
                state.detail?.let { detail ->
                    // 追更：状态要单独查（详情里没有这个字段），因此未登录时不显示，
                    // 免得给出一个必然失败、还得多跳一次登录页的按钮
                    if (repo.auth.isLoggedIn) {
                        JmIconButton(onClick = { vm.toggleTracking(onNeedLogin) }) {
                            Icon(
                                imageVector = if (state.tracked) {
                                    Icons.Filled.NotificationsActive
                                } else {
                                    Icons.Filled.NotificationsNone
                                },
                                contentDescription = if (state.tracked) stringResource(R.string.detail_untrack_cd) else stringResource(R.string.detail_track_cd),
                                tint = if (state.tracked) c.accent else c.textSecondary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    JmIconButton(
                        onClick = { vm.toggleFavorite(onNeedLogin) },
                        enabled = !state.togglingFavorite,
                    ) {
                        Icon(
                            imageVector = if (detail.isFavorite) {
                                Icons.Filled.Bookmark
                            } else {
                                Icons.Filled.BookmarkBorder
                            },
                            contentDescription = if (detail.isFavorite) stringResource(R.string.detail_unfavorite_cd) else stringResource(R.string.detail_favorite_cd),
                            tint = if (detail.isFavorite) c.accent else c.textSecondary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    // 复制分享链接。域名取自 setting 的 main_web_host；拿不到就不显示，
                    // 免得给出一个打不开的地址（站点会换域名）。
                    webHost?.let { host ->
                        JmIconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString("$host/album/$comicId"))
                                android.widget.Toast.makeText(
                                    context,
                                    context.getString(R.string.detail_share_copied),
                                    android.widget.Toast.LENGTH_SHORT,
                                ).show()
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = stringResource(R.string.detail_share_cd),
                                tint = c.textSecondary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    // 复制标题与作者：issue #17 里提到的后续需求。做成独立按钮而不是长按，
                    // 是因为作者那一行已经绑定了「长按屏蔽」，再叠手势会互相抢事件。
                    if (detail.name.orEmpty().isNotBlank() || detail.author.isNotEmpty()) {
                        JmIconButton(
                            onClick = {
                                val title = detail.name.orEmpty()
                                val authors = detail.author.joinToString("、")
                                clipboard.setText(AnnotatedString(if (authors.isBlank()) title else "$title — $authors"))
                                android.widget.Toast.makeText(
                                    context,
                                    context.getString(R.string.detail_copy_info_done),
                                    android.widget.Toast.LENGTH_SHORT,
                                ).show()
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = stringResource(R.string.detail_copy_info_cd),
                                tint = c.textSecondary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            },
        )

        val actionId = state.actionNoticeRes
        val likeId = state.likeNoticeRes
        val noticeText = when {
            // 注意要按**占位符个数**传参：`detail_download_started_with_size` 是两个参数，
            // 只传一个会抛 MissingFormatArgumentException —— 整个应用直接闪退。
            actionId != null -> {
                // 先取到局部变量：delegated property 不能 smart cast
                val arg1 = state.actionNoticeArg
                val arg2 = state.actionNoticeArg2
                when {
                    arg2 != null -> stringResource(actionId, arg1.orEmpty(), arg2)
                    arg1 != null -> stringResource(actionId, arg1)
                    else -> stringResource(actionId)
                }
            }
            likeId != null -> stringResource(likeId)
            else -> (state.actionNotice ?: state.favoriteNotice ?: state.likeNotice).plainText()
        }
        noticeText?.let { notice ->
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                level = GlassLevel.Card,
                shape = RectangleShape,
                cornerRadius = 0.dp,
            ) {
                Text(
                    text = notice,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.text,
                    modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
                )
            }
        }

        // 加载态与完成态走的是**同一个 DetailContent**，只有头部以下的 item 不同。
        //
        // 以前这里是 when 的两个分支、两种布局，封面节点会随分支切换被销毁重建，
        // 共享元素动画到那一刻就断了。现在头部由 [DetailHeader] 在同一个 item 里画，
        // 数据到达只是文字变了。
        DetailContent(
            detailOrNull = state.detail,
            relatedItems = state.relatedItems,
            repo = repo,
            comicId = comicId,
            initialCoverUrl = initialCoverUrl,
            initialTitle = initialTitle,
            loading = state.loading && state.detail == null,
            error = state.error,
            onRetry = { vm.load() },
            readEntry = state.readEntry,
            onLike = { vm.like(onNeedLogin) },
            onOpenComic = onOpenComic,
            onReadChapter = onReadChapter,
            onOpenTag = onOpenTag,
            onOpenComments = onOpenComments,
            onDownload = { vm.requestDownload(onNeedLogin, onDownloadReady) },
            onOpenTagPicker = { vm.setTagPicker(true) },
            blockedTags = state.blockedTags,
            blockedAuthor = state.blockedAuthor,
            blockedWork = state.blockedWork,
            onBlockTag = { vm.blockTag(it) },
            onBlockAuthor = { vm.blockAuthor(it) },
            onUnblockTag = { vm.unblockTag(it) },
            onUnblockAuthor = { vm.unblockAuthor() },
            onBlockWork = { vm.blockWork() },
            onUnblockWork = { vm.unblockWork() },
        )
    }

    if (state.tagPickerVisible) {
        TagPickerDialog(
            tags = state.detail?.tags.orEmpty(),
            onDismiss = { vm.setTagPicker(false) },
            onConfirm = { tags -> vm.favoriteTags(tags, onNeedLogin) },
        )
    }

    if (state.folderPickerVisible) {
        FolderPickerDialog(
            title = stringResource(R.string.detail_move_to_favorites),
            folders = state.folders,
            onDismiss = { vm.dismissFolderPicker() },
            onPick = { folder -> vm.moveToFolder(folder.folderId) },
            onSkip = { vm.dismissFolderPicker() },
            skipLabel = stringResource(R.string.folder_skip_only_fav),
        )
    }
}

/**
 * 详情页的头部：封面 + 右侧标题那一行。
 *
 * 加载态与完成态**共用这一个** composable —— 封面尺寸（120dp / 3:4）、内边距、
 * 行内间距只在这里写一次，两态之间只有文字内容不同。这正是共享元素需要的：
 * 「触发后的位置」必须在第一帧就存在（见 [jmSharedElement]）；以前封面是等
 * `album` 返回之后才出现的，动画开始时找不到目标矩形，用户只看到前半段。
 *
 * 右侧那一列是 `weight(1f)`，它内容的多少**不影响封面的矩形** ——
 * 所以作者 / 页数 / 点赞 / 更新时间在加载态缺省是安全的，不会把封面挤走。
 */
@Composable
private fun DetailHeader(
    comicId: String,
    coverUrl: String,
    title: String,
    author: String,
    pageInfo: String,
    liked: Boolean,
    likes: Int,
    addTime: String?,
    blockedAuthor: Boolean,
    /** 为空表示还没有数据：不显示点赞按钮（它要联网，加载态画出来也点不了）。 */
    onLike: (() -> Unit)?,
    onBlockAuthor: (() -> Unit)?,
) {
    val c = JmTheme.colors
    // HyperOS 式 hero（2.4.0）：封面自身做背景并高斯模糊，前景再放封面与标题。
    // 模糊只作用在这一块 hero 上，滚动时它会随列表滚出，不会给整页持续付费。
    // 视差只挂在**背后那张模糊封面**上，不挂整块 hero —— 前景（封面缩略图、漫画名）
    // 跟着列表向上走即可，不缩放、不位移。
    //
    // 背景放 1.15 倍：位移让它的上边缘往下走时，不会在 hero 顶部露出空白。
    // （2.6.1.2 起没有渐变蒙板，原因见下面那一大段注释。）
    // 2.6.1.2 起 hero 背后什么都不画：没有模糊封面、没有渐变蒙板。
    // 封面缩略图与标题直接压在页面背景上（浅色 #F2F3F5 / 深色 #000000，跟着主题走）。
    Box(Modifier.fillMaxWidth()) {
        // 渐变蒙板：**深色与浅色同形**，都是「越往上越实、往下淡出」。
        //
        // 之前两套主题是不一样的：深色画 0.10 → 0.92 的斜坡（越往下越黑，到 hero 底还往下
        // 延伸 16dp），浅色是均匀 0.55 再淡出（越往上越实）。同样是蒙板，方向相反，
        // 深色里那条黑带和浅色里那条白带就是同一个问题的两面。
        // 现在统一成浅色的样子：只盖封面那一块（顶部留白 + 120dp × 4:3），
        // 前 80% 均匀 0.55，最后 20% 淡回透明。颜色仍取 backdrop（浅色近白、深色纯黑），
        // 所以深色下是"越往上越实、往下淡出"的暗色版本，方向与浅色一致。
        val veilEndPx = with(androidx.compose.ui.platform.LocalDensity.current) {
            (Spacing.xl + 120.dp * (4f / 3f)).toPx()
        }
        Box(
            Modifier.matchParentSize().drawBehind {
                drawRect(
                    brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                        0f to c.backdrop.first().copy(alpha = 0.55f),
                        0.80f to c.backdrop.first().copy(alpha = 0.55f),
                        1f to androidx.compose.ui.graphics.Color.Transparent,
                        startY = 0f,
                        endY = veilEndPx,
                    ),
                )
            },
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(
                start = Spacing.lg,
                end = Spacing.lg,
                top = Spacing.xl,
                bottom = Spacing.md,
            ),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
        AsyncImage(
            model = coverUrl,
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .width(120.dp)
                .aspectRatio(3f / 4f)
                // 触发后的位置：与列表里那张封面共用同一个键，
                // 于是封面从"触发前它在列表里的矩形"连续变成"这里的矩形"。
                .jmSharedElement(jmComicSharedKey(comicId))
                .clip(jmShape(Radius.lg)),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = c.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.detail_id_fmt, comicId),
                style = MaterialTheme.typography.labelSmall,
                color = c.textTertiary,
            )
            if (author.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.detail_author_fmt, author),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (blockedAuthor) c.textTertiary else c.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    // 长按作者即屏蔽（加入关键词名单）。与标签用同一套手势，
                    // 免得为「屏蔽」再塞一排按钮把详情页撑长
                    modifier = if (onBlockAuthor != null) {
                        Modifier.combinedClickable(onClick = {}, onLongClick = onBlockAuthor)
                    } else {
                        Modifier
                    },
                )
            }
            if (pageInfo.isNotEmpty()) {
                Text(
                    text = pageInfo,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textTertiary,
                )
            }
            if (onLike != null) {
                // 点赞：未点过用描边心形，点过用实心强调色
                Surface(
                    shape = jmShape(Radius.xs),
                    color = if (liked) c.accentSoft else c.surfaceSunken,
                    onClick = onLike,
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = Spacing.sm,
                            vertical = Spacing.xxs,
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (liked) {
                                Icons.Filled.Favorite
                            } else {
                                Icons.Filled.FavoriteBorder
                            },
                            contentDescription = if (liked) stringResource(R.string.detail_liked_cd) else stringResource(R.string.detail_like_cd),
                            tint = if (liked) c.accent else c.textTertiary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            // 原始数字（180043）要数零；换成「18万」一眼读完
                            text = " " + com.jmnext.data.CountFormat.short(likes),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (liked) c.accent else c.textSecondary,
                        )
                    }
                }
            }
            // 服务端这一栏给的是 Unix 秒（"1797087377"），直接印出来用户看不懂。
            formatAddTime(addTime)?.let {
                Text(stringResource(R.string.detail_updated_fmt, it), style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
            }
        }
        }
    }
}

@Composable
private fun DetailContent(
    /** 数据还没到时为 null：头部照样画，下面只放状态提示。 */
    detailOrNull: AlbumDetail?,
    relatedItems: List<ListItem>,
    repo: JmRepository,
    comicId: String,
    initialCoverUrl: String,
    initialTitle: String,
    loading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    readEntry: ReadEntry?,
    onOpenComic: (ComicTarget) -> Unit,
    onReadChapter: (String) -> Unit,
    onOpenTag: (String) -> Unit,
    onLike: () -> Unit,
    onOpenComments: () -> Unit,
    onDownload: () -> Unit,
    onOpenTagPicker: () -> Unit,
    /** 命中本地屏蔽规则的标签与作者：页面顶部据此给提示，标签也据此画成删除线。 */
    blockedTags: List<String>,
    blockedAuthor: Boolean,
    /** 本子号是否被屏蔽（列表里同步生效，详情页给提示与取消入口）。 */
    blockedWork: Boolean,
    onBlockTag: (String) -> Unit,
    onBlockAuthor: (String) -> Unit,
    onUnblockTag: (String) -> Unit,
    onUnblockAuthor: () -> Unit,
    onBlockWork: () -> Unit,
    onUnblockWork: () -> Unit,
) {
    val c = JmTheme.colors
    val worksLabel = stringResource(R.string.detail_works)
    val actorsLabel = stringResource(R.string.detail_actors)
    // 默认停在第一章所在的那一页目录
    var chapterPage by rememberSaveable { mutableIntStateOf(0) }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()

    Box(Modifier.fillMaxSize()) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = Spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        // 头部：封面 + 元信息。
        //
        // **加载态与完成态共用这一个 item、这一个 composable**（key 也相同），
        // 所以封面的共享元素节点从第一帧到数据到达一直是同一个，不会被销毁重建，
        // 数据到达时只是文字变多 —— 见 [DetailHeader]。
        item(key = "head") {
            val detail = detailOrNull
            val cover = detail?.let { repo.coverUrl(it.id, it.addTime) }.orEmpty()
            DetailHeader(
                comicId = comicId,
                // 数据到了以它为准（地址通常一致），没到就用列表侧带来的；
                // 两者都空才退回按 id 拼模板 —— 关键是这一帧就有封面可画。
                coverUrl = cover.ifBlank { initialCoverUrl.ifBlank { repo.coverUrl(comicId) } },
                title = detail?.name?.takeIf { it.isNotBlank() } ?: initialTitle,
                author = detail?.author?.joinToString("、").orEmpty(),
                pageInfo = detail?.let { d ->
                    buildString {
                        append(stringResource(R.string.detail_pages_fmt, d.totalPhotos))
                        if (d.commentTotal > 0) append(stringResource(R.string.detail_comments_fmt, d.commentTotal))
                    }
                }.orEmpty(),
                liked = detail?.liked == true,
                likes = detail?.likes ?: 0,
                addTime = detail?.addTime,
                blockedAuthor = blockedAuthor,
                // 还没有数据时不显示点赞按钮：它要联网，画出来也点不了
                onLike = if (detail == null) null else onLike,
                onBlockAuthor = detail?.author?.firstOrNull()?.let { first -> { onBlockAuthor(first) } },
            )
        }

        // 数据还没到（或只剩错误）：头部已经占住了它最终的位置，这里只补状态提示。
        // 这句之后直接结束 —— 下面所有 item 都假定有数据。
        val detail = detailOrNull
        if (detail == null) {
            item(key = "state") {
                when {
                    loading -> LoadingBox()

                    error != null -> ErrorBox(message = error, onRetry = onRetry)

                    // 兜底：加载结束却没有内容也没有错误（例如异常没有 message）时，
                    // 之前这里什么都不渲染，用户面对的是一张只有顶栏的白屏，且没有重试入口
                    else -> ErrorBox(message = stringResource(R.string.detail_load_failed), onRetry = onRetry)
                }
            }
            return@LazyColumn
        }

        // 作者 / 作品 / 演员 / 标签：四类都是"点了去搜索"，合并成一个可换行的 FlowRow（2.4.0）。
        // 之前是 4 个 item、4 条横向列表，详情页往下就是一条条"标签横条"；现在视觉上只有一块。
        val hasChips = detail.author.isNotEmpty() || detail.works.isNotEmpty() ||
            detail.actors.isNotEmpty() || detail.tags.isNotEmpty()
        if (hasChips) {
            item(key = "chips") {
                androidx.compose.foundation.layout.FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    detail.author.forEach { author ->
                        CategoryChip(author, onClick = { onOpenTag(author) })
                    }
                    if (detail.works.isNotEmpty()) {
                        Text(
                            text = worksLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textTertiary,
                        )
                        detail.works.forEach { value ->
                            CategoryChip(value, onClick = { onOpenTag(value) })
                        }
                    }
                    if (detail.actors.isNotEmpty()) {
                        Text(
                            text = actorsLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textTertiary,
                        )
                        detail.actors.forEach { value ->
                            CategoryChip(value, onClick = { onOpenTag(value) })
                        }
                    }
                    detail.tags.forEach { tag ->
                        CategoryChip(
                            text = tag,
                            onClick = { onOpenTag(tag) },
                            onLongClick = { onBlockTag(tag) },
                            blocked = blockedTags.any { it.equals(tag, ignoreCase = true) },
                        )
                    }
                }
            }
        }

        // 命中屏蔽规则时的提示条：不遮住内容，只说明「为什么你可能不想看」。
        // 每条命中单独一行、各自带「移除」，这样点哪个就只撤销哪条规则 ——
        // 之前只给第一个标签一个「不再屏蔽」，用户点下去会以为全部撤销了。
        if (blockedTags.isNotEmpty() || blockedAuthor) {
            item(key = "blocked") {
                com.jmnext.ui.components.JmCard(
                    modifier = Modifier.padding(horizontal = Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
                ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Block,
                                contentDescription = null,
                                tint = c.textTertiary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.detail_by_rules),
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textSecondary,
                                modifier = Modifier.padding(start = Spacing.sm),
                            )
                        }
                        blockedTags.forEach { tag ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // 有译文就「中文名（原文）」，一眼能看出命中的是哪条规则
                                val shown = com.jmnext.ui.LocalTagDisplay.current(tag)
                                val label = if (shown == tag) tag else "$shown（$tag）"
                                Text(
                                    text = stringResource(R.string.detail_blocked_tags_fmt, label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textSecondary,
                                    modifier = Modifier.weight(1f),
                                )
                                JmTextButton(onClick = { onUnblockTag(tag) }) {
                                    Text(stringResource(R.string.detail_block_remove), color = c.accent)
                                }
                            }
                        }
                        if (blockedWork) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.detail_blocked_work_row),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textSecondary,
                                    modifier = Modifier.weight(1f),
                                )
                                JmTextButton(onClick = onUnblockWork) {
                                    Text(stringResource(R.string.detail_block_remove), color = c.accent)
                                }
                            }
                        }
                        if (blockedAuthor) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.detail_blocked_author_row),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textSecondary,
                                    modifier = Modifier.weight(1f),
                                )
                                JmTextButton(onClick = onUnblockAuthor) {
                                    Text(stringResource(R.string.detail_block_remove), color = c.accent)
                                }
                            }
                    }
                }
            }
        }

        // 简介
        detail.description?.takeIf { it.isNotBlank() }?.let { desc ->
            item(key = "desc") {
                com.jmnext.ui.components.JmCard(
                    modifier = Modifier.padding(horizontal = Spacing.lg),
                    padding = Spacing.lg,
                ) {
                    Text(
                        text = desc,
                        style = MaterialTheme.typography.bodyLarge,
                        color = c.textSecondary,
                    )
                }
            }
        }

        // 下载：官方是独立页面（`/comic/detail/download`）并配了一段下载说明与验证码，
        // 这里做成一个动作 —— 拿到服务端给的 download_url 后交给系统下载器，
        // 不在应用里另造一个下载管理器（系统那个能断点续传、能后台、能通知）。
        // 动作组（2.4.0）：下载 / 标签收藏 / 评论合并成**一张卡里的三行**。
        // 之前是三个独立 item、三张卡，详情页越往下越像"控件堆场"；HyperOS 的做法是
        // 一个分组只放一组同类动作，组内用分隔线读行。
        item(key = "actions") {
            com.jmnext.ui.components.JmCard(modifier = Modifier.padding(horizontal = Spacing.lg)) {
                var rowIndex = 0
                val totalRows = 2 + if (detail.tags.isNotEmpty()) 1 else 0

                @Composable
                fun ActionRow(
                    icon: androidx.compose.ui.graphics.vector.ImageVector,
                    label: String,
                    trailing: String?,
                    onClick: () -> Unit,
                ) {
                    val isLast = rowIndex == totalRows - 1
                    rowIndex++
                    val interaction = androidx.compose.foundation.interaction.MutableInteractionSource()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .jmPressScale(interaction)
                            .clickable(
                                interactionSource = interaction,
                                indication = null,
                                onClick = onClick,
                            )
                            .then(
                                if (!isLast) {
                                    Modifier.drawBehind {
                                        drawLine(
                                            color = c.stroke,
                                            start = Offset(0f, size.height),
                                            end = Offset(size.width, size.height),
                                            strokeWidth = 1.dp.toPx(),
                                        )
                                    }
                                } else {
                                    Modifier
                                },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    ) {
                        Icon(icon, contentDescription = null, tint = c.accent, modifier = Modifier.size(20.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = c.text,
                            modifier = Modifier.weight(1f),
                        )
                        trailing?.let {
                            Text(it, style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
                        }
                        Icon(
                            imageVector = Icons.Filled.ChevronRight,
                            contentDescription = null,
                            tint = c.textTertiary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                ActionRow(
                    icon = Icons.Filled.Download,
                    label = stringResource(R.string.detail_download_album),
                    trailing = stringResource(R.string.detail_download_system),
                    onClick = onDownload,
                )
                if (detail.tags.isNotEmpty()) {
                    ActionRow(
                        icon = Icons.Filled.BookmarkAdd,
                        label = stringResource(R.string.detail_favorite_tags),
                        trailing = null,
                        onClick = onOpenTagPicker,
                    )
                }
                // 按本子号屏蔽：和标签屏蔽共用一份名单，这里做成可切换的一行
                ActionRow(
                    icon = Icons.Filled.Block,
                    label = if (blockedWork) {
                        stringResource(R.string.detail_block_work_done, detail.id)
                    } else {
                        stringResource(R.string.detail_block_work)
                    },
                    trailing = null,
                    onClick = { if (blockedWork) onUnblockWork() else onBlockWork() },
                )
                ActionRow(
                    icon = Icons.Filled.ChatBubbleOutline,
                    label = stringResource(R.string.detail_comments),
                    trailing = if (detail.commentTotal > 0) {
                        // 评论数同上：上万之后用「万」，避免一长串数字
                        stringResource(
                            R.string.detail_comment_total_fmt,
                            com.jmnext.data.CountFormat.short(detail.commentTotal),
                        )
                    } else {
                        stringResource(R.string.detail_no_comments)
                    },
                    onClick = onOpenComments,
                )
            }
        }

        // 阅读入口：**任何作品形态都必须有**。放在最前，它是本页最主要的动作。
        // 无章节的作品（series 为空）同样有入口，走作品 id 自身。
        readEntry?.let { entry ->
            item(key = "read-entry") {
                com.jmnext.ui.components.JmCard(
                    modifier = Modifier.padding(horizontal = Spacing.lg),
                    level = GlassLevel.Raised,
                    padding = Spacing.lg,
                    tinted = true,
                    onClick = { onReadChapter(entry.chapterId) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = c.accent,
                            modifier = Modifier.size(24.dp),
                        )
                        Text(
                            text = if (entry.index > 0) stringResource(entry.labelRes, entry.index) else stringResource(entry.labelRes),
                            style = MaterialTheme.typography.titleMedium,
                            color = c.text,
                            modifier = Modifier.padding(start = Spacing.sm),
                        )
                    }
                }
            }
        }

        // 章节目录：只有一项时列表没有意义（上面已有「开始阅读」），故不展示
        if (detail.series.size > 1) {
            item(key = "chapters-head") {
                Text(
                    text = stringResource(R.string.detail_chapters_fmt, detail.series.size),
                    style = MaterialTheme.typography.titleLarge,
                    color = c.text,
                    modifier = Modifier.padding(horizontal = Spacing.lg),
                )
            }
            item(key = "chapters") {
                ChapterPager(
                    series = detail.series,
                    page = chapterPage,
                    onPageChange = { chapterPage = it },
                    onReadChapter = onReadChapter,
                )
            }
        }

        // 相关推荐：优先按当前角色/IP 搜索，没有结果时回退服务端列表
        if (relatedItems.isNotEmpty()) {
            item(key = "related-head") {
                Text(
                    text = stringResource(R.string.detail_related),
                    style = MaterialTheme.typography.titleLarge,
                    color = c.text,
                    modifier = Modifier.padding(horizontal = Spacing.lg),
                )
            }
            item(key = "related") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = Spacing.lg),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    items(relatedItems, key = { it.id }) { comic ->
                        val cover = repo.coverUrl(comic)
                        ComicCard(
                            item = comic,
                            coverUrl = cover,
                            onClick = {
                                onOpenComic(ComicTarget(comic.id, cover, comic.name.orEmpty()))
                            },
                            onLongClick = com.jmnext.ui.rememberComicLongPress(comic),
                        )
                    }
                }
            }
        }
    }

    // 详情页右缘左滑进入评论：只占很窄的边缘，避免和章节/相关推荐的横向滚动抢手势。
    Box(
        modifier = Modifier
            .align(Alignment.CenterEnd)
            .fillMaxHeight()
            .width(28.dp)
            .pointerInput(onOpenComments) {
                var distance = 0f
                detectHorizontalDragGestures(
                    onDragStart = { distance = 0f },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        distance += dragAmount
                    },
                    onDragEnd = {
                        if (distance <= -48f) onOpenComments()
                    },
                )
            },
    )
    }
}

/** 章节目录分页器。每页 10 章，与源码一致。 */
@Composable
private fun ChapterPager(
    series: List<SeriesItem>,
    page: Int,
    onPageChange: (Int) -> Unit,
    onReadChapter: (String) -> Unit,
) {
    val c = JmTheme.colors
    val chunkSize = 10
    val pageCount = (series.size + chunkSize - 1) / chunkSize
    val safePage = page.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
    val slice = series.drop(safePage * chunkSize).take(chunkSize)

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        // 章节目录改成一组行（分组列表）：一块表面 + 行内分隔线 + 行尾箭头，
        // 不再每话一张卡 —— 一部作品几十话，卡片会叠成一堵墙。
        com.jmnext.ui.components.GlassSurface(
            cornerRadius = com.jmnext.ui.theme.Radius.lg,
            modifier = Modifier.fillMaxWidth(),
            level = GlassLevel.Card,
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.md)) {
                slice.forEachIndexed { index, chapter ->
                    val number = safePage * chunkSize + index + 1
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable { onReadChapter(chapter.id) }
                            .drawBehind {
                                if (index != slice.lastIndex) {
                                    drawLine(
                                        color = c.stroke,
                                        start = Offset(0f, size.height),
                                        end = Offset(size.width, size.height),
                                        strokeWidth = 1.dp.toPx(),
                                    )
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = chapter.sort ?: number.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            color = c.accent,
                            modifier = Modifier.width(48.dp),
                        )
                        Text(
                            text = chapter.name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.reader_chapter_fmt, number),
                            style = MaterialTheme.typography.bodyLarge,
                            color = c.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.Filled.ChevronRight,
                            contentDescription = null,
                            tint = c.textTertiary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        if (pageCount > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                JmIconButton(
                    onClick = { onPageChange(safePage - 1) },
                    enabled = safePage > 0,
                ) {
                    Icon(
                        Icons.Filled.ChevronLeft,
                        contentDescription = stringResource(R.string.detail_prev_page),
                        tint = if (safePage > 0) c.accent else c.textTertiary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                JmTextButton(onClick = { onPageChange(0) }) {
                    Text("${safePage + 1} / $pageCount", color = c.textSecondary)
                }
                JmIconButton(
                    onClick = { onPageChange(safePage + 1) },
                    enabled = safePage < pageCount - 1,
                ) {
                    Icon(
                        Icons.Filled.ChevronRight,
                        contentDescription = stringResource(R.string.detail_next_page),
                        tint = if (safePage < pageCount - 1) c.accent else c.textTertiary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

/**
 * 「更新」那一行的时间。
 *
 * 接口给的是 Unix 秒字符串（实测 `1797087377`），之前原样显示在界面上，
 * 看起来像一串编号。这里转成 `yyyy-MM-dd`；本来就带日期的字符串原样保留；
 * 既不是数字也不是日期就返回 null（宁可不显示，也不要印垃圾）。
 */
private fun formatAddTime(raw: String?): String? {
    val v = raw?.trim().orEmpty()
    if (v.isEmpty()) return null
    val sec = v.toLongOrNull()
    return if (sec != null && sec > 0) {
        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
            .format(java.util.Date(sec * 1000))
    } else {
        v.takeIf { it.any(Char::isLetter) }
    }
}
