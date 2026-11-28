package com.jmnext.data.prefs

import com.jmnext.data.remote.JmJson
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

/**
 * 收藏 / 历史 / 屏蔽的存储后端。
 *
 * 抽出这一层是为了让 **Android 用 SQLite 关系表**，而 **桌面端继续用 JSON 键值**：
 * `shared` 是 JVM 模块，不能依赖 `android.database`，所以 SQLite 实现只能放在 `app`。
 * store 类（[FavoriteStore] / [HistoryStore] / [BlockStore]）只依赖本接口，行为不变。
 */
interface LibraryBackend {
    fun favorites(namespace: String): List<FavoriteEntry>
    fun replaceFavorites(namespace: String, list: List<FavoriteEntry>)

    fun history(namespace: String): List<HistoryEntry>
    fun replaceHistory(namespace: String, list: List<HistoryEntry>)

    fun blocks(kind: BlockKind): Set<String>
    fun replaceBlocks(kind: BlockKind, values: Set<String>)
}

/**
 * 桌面端/旧数据的 JSON 后端：键名与迁移前完全一致，方便一次性迁移和回滚。
 */
class JsonLibraryBackend(private val kv: KeyValueStore) : LibraryBackend {
    private val favoriteSerializer = ListSerializer(FavoriteEntry.serializer())
    private val historySerializer = ListSerializer(HistoryEntry.serializer())
    private val stringListSerializer = ListSerializer(String.serializer())

    private fun favKey(ns: String) = "favorites_$ns"
    private fun histKey(ns: String) = "history_$ns"
    private fun blockKey(kind: BlockKind) = when (kind) {
        BlockKind.Word -> "words"
        BlockKind.Tag -> "tags"
        BlockKind.Category -> "categories"
    }

    override fun favorites(namespace: String): List<FavoriteEntry> = runCatching {
        kv.getString(favKey(namespace))?.let { JmJson.decodeFromString(favoriteSerializer, it) }
    }.getOrNull().orEmpty()

    override fun replaceFavorites(namespace: String, list: List<FavoriteEntry>) =
        kv.putString(favKey(namespace), JmJson.encodeToString(favoriteSerializer, list))

    override fun history(namespace: String): List<HistoryEntry> = runCatching {
        kv.getString(histKey(namespace))?.let { JmJson.decodeFromString(historySerializer, it) }
    }.getOrNull().orEmpty()

    override fun replaceHistory(namespace: String, list: List<HistoryEntry>) =
        kv.putString(histKey(namespace), JmJson.encodeToString(historySerializer, list))

    override fun blocks(kind: BlockKind): Set<String> = runCatching {
        kv.getString(blockKey(kind))?.let {
            JmJson.decodeFromString(stringListSerializer, it).toSet()
        }
    }.getOrNull().orEmpty()

    override fun replaceBlocks(kind: BlockKind, values: Set<String>) =
        kv.putString(blockKey(kind), JmJson.encodeToString(stringListSerializer, values.toList()))
}
