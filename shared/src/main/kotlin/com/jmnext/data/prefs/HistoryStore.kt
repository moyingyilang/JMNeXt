package com.jmnext.data.prefs

import kotlinx.serialization.Serializable

/**
 * 本地库命名空间。
 *
 * 与账号无关：换号、退登都不影响它。收藏/历史/屏蔽的用户数据一律写这里，
 * 账号数据只在展示时「并集补充」进来（本地优先），这样用户不会因为切换账号丢东西。
 */
const val LOCAL_NAMESPACE = "local"

/** 一条阅读历史。字段都带默认值，方便以后加字段时不破坏旧数据。 */
@Serializable
data class HistoryEntry(
    val aid: String,
    /** 最后读到的章节 id；空表示只知道读过这本、不知道读到哪。 */
    val chapterId: String = "",
    /** 该话内的页码（0 起）。 */
    val page: Int = 0,
    /** 标题与封面的**快照** —— 断网时也要能显示列表，不能依赖再请求一次。 */
    val title: String = "",
    val cover: String? = null,
    val updatedAt: Long = 0L,
    /**
     * 数据来源（`local` / `account`）。
     *
     * 合并策略是**并集、本地优先**：本地条目永远保留（换号、退登后都还在），
     * 账号条目只在登录时补充进来；同一作品两边都有时用本地那条的字段。
     * 界面据此标注来源，用户能看出「这条不会同步到账号」。
     */
    val source: String = "local",
)

/**
 * 阅读历史（**本地为主**）。
 *
 * 设计取舍：
 * - **不以服务端为准**：服务端的观看历史只在个别接口返回、粒度到作品，断网就没有。
 *   用户要的是"我读过什么"永远可见，所以本地是唯一数据源，服务端只用于首次导入。
 * - **不承诺追更**：服务端没有稳定的增量更新能力，所以不做"作品更新提醒"（用户已接受）。
 * - **命名空间按调用传参，不存进实例**：如果用 `by lazy` 的单例把命名空间定死，
 *   那么"未登录时启动、之后登录"或"换号"都会继续写进旧命名空间 —— 隔离直接失效。
 *   所以 `namespace` 是每个方法的第一参数，调用方每次都传当前账号的命名空间。
 * - **不设上限**（2.3.4.0 起）：重度用户要的是超长期记录，不再按条数淘汰。
 * - 写入是"整表重写"（条目量级是几百，JSON 序列化在毫秒级），
 *   这样进程被杀时要么旧表完整、要么新表完整，不会出现半条记录。
 */
class HistoryStore(
    private val backend: LibraryBackend,
    private val limit: Int = Int.MAX_VALUE,
) {
    /** 兼容桌面端/旧测试：直接传 [KeyValueStore] 时走 JSON 后端。 */
    constructor(kv: KeyValueStore, limit: Int = Int.MAX_VALUE) : this(JsonLibraryBackend(kv), limit)

    fun all(namespace: String): List<HistoryEntry> = backend.history(namespace)

    /** 记一次阅读。同一作品只保留最新一条（读第 3 话会顶掉第 2 话）。 */
    fun record(namespace: String, entry: HistoryEntry) {
        if (entry.aid.isBlank()) return
        val now = entry.updatedAt.takeIf { it > 0L } ?: System.currentTimeMillis()
        val merged = (listOf(entry.copy(updatedAt = now)) + all(namespace).filterNot { it.aid == entry.aid })
            .sortedByDescending { it.updatedAt }
            .take(limit)
        save(namespace, merged)
    }

    fun remove(namespace: String, aid: String) = save(namespace, all(namespace).filterNot { it.aid == aid })

    /**
     * 把服务端导入的条目并进本地（2.3.4.0）。
     *
     * 只写入本地没有的作品；`updatedAt` 由调用方给成「比所有本地记录都早、内部按服务端顺序递增」的合成值，
     * 这样首次全量导入的记录会整体沉到列表底部，之后本地的真实阅读时间永远排在它们之上。
     */
    fun mergeImported(namespace: String, incoming: List<HistoryEntry>) {
        if (incoming.isEmpty()) return
        val merged = (all(namespace) + incoming)
            .associateBy { it.aid }
            .values
            .sortedByDescending { it.updatedAt }
        save(namespace, merged)
    }

    fun clear(namespace: String) = backend.replaceHistory(namespace, emptyList())

    private fun save(namespace: String, list: List<HistoryEntry>) = backend.replaceHistory(namespace, list)
}

/** 一条收藏。 */
@Serializable
data class FavoriteEntry(
    val aid: String,
    /** 服务端收藏夹 id；空表示"全部/默认夹"。 */
    val folderId: String = "",
    val title: String = "",
    val cover: String? = null,
    val addedAt: Long = 0L,
    /** 数据来源：`local` / `account`。合并策略见 [HistoryEntry.source]。 */
    val source: String = "local",
)

/**
 * 收藏（**本地为主**）。与 [HistoryStore] 同一套取舍（本地为准、命名空间按调用传、
 * 上限 1000 条、整表重写）。额外一条：`toggle` 幂等 —— 已存在则删、不存在则加。
 */
class FavoriteStore(
    private val backend: LibraryBackend,
    private val limit: Int = 1000,
) {
    /** 兼容桌面端/旧测试：直接传 [KeyValueStore] 时走 JSON 后端。 */
    constructor(kv: KeyValueStore, limit: Int = 1000) : this(JsonLibraryBackend(kv), limit)

    /** 明确"设为已收藏"。与 toggle 不同：已是收藏态时不翻转，用于成功响应后的落库。 */
    fun add(namespace: String, entry: FavoriteEntry) {
        if (entry.aid.isBlank()) return
        backend.clearDeleted(namespace, entry.aid)   // 用户重新收藏，墓碑作废
        val current = all(namespace)
        if (current.any { it.aid == entry.aid }) return
        val now = entry.addedAt.takeIf { it > 0L } ?: System.currentTimeMillis()
        save(
            namespace,
            (listOf(entry.copy(addedAt = now)) + current).sortedByDescending { it.addedAt }.take(limit),
        )
    }

    /** 明确"设为未收藏"：删本地记录并留墓碑，避免下次从账号拉回来复活。 */
    fun removeAid(namespace: String, aid: String) {
        backend.markDeleted(namespace, aid)
        save(namespace, all(namespace).filterNot { it.aid == aid })
    }

    /** 本地删过的作品 id（合并账号数据时要跳过）。 */
    fun tombstones(namespace: String): Set<String> = backend.deletedAids(namespace)

    fun all(namespace: String): List<FavoriteEntry> = backend.favorites(namespace)

    fun has(namespace: String, aid: String): Boolean = all(namespace).any { it.aid == aid }

    /** 幂等切换，返回切换后是否处于"已收藏"。 */
    fun toggle(namespace: String, entry: FavoriteEntry): Boolean {
        if (entry.aid.isBlank()) return false
        val current = all(namespace)
        if (current.any { it.aid == entry.aid }) {
            save(namespace, current.filterNot { it.aid == entry.aid })
            return false
        }
        val now = entry.addedAt.takeIf { it > 0L } ?: System.currentTimeMillis()
        save(
            namespace,
            (listOf(entry.copy(addedAt = now)) + current).sortedByDescending { it.addedAt }.take(limit),
        )
        return true
    }

    fun clear(namespace: String) = backend.replaceFavorites(namespace, emptyList())

    private fun save(namespace: String, list: List<FavoriteEntry>) = backend.replaceFavorites(namespace, list)
}
