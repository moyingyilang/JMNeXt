package com.jmnext.data.prefs

import com.jmnext.data.BlockRules
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 屏蔽名单的持久化。
 *
 * 用 SharedPreferences 存三份字符串数组（JSON），与 [AppPrefs] / [ReadProgressStore] 同一套路：
 * 条目数量是人手加的（几十条量级），不需要数据库，也就不必引入 Room/SQLite
 * —— 参考项目用了两个 SQLite 表，那是它自己的架构选择。
 *
 * 规则同时以 [state] 暴露成 Flow：列表页在规则变化后要重新过滤，
 * 而「我的 → 屏蔽设置」的增删都发生在别的页面上。
 */
class BlockStore(private val backend: LibraryBackend) : BlockStoreApi {

    /** 兼容桌面端/旧测试：直接传 [KeyValueStore] 时走 JSON 后端。 */
    constructor(kv: KeyValueStore) : this(JsonLibraryBackend(kv))

    private val _state = MutableStateFlow(read())
    override val state: StateFlow<BlockRules> = _state.asStateFlow()

    /** 当前规则的快照。列表过滤在数据层调用，走这里拿。 */
    override fun snapshot(): BlockRules = _state.value

    override fun addWord(word: String) = update { it.copy(words = it.words + word) }
    override fun removeWord(word: String) = update { it.copy(words = it.words - word) }
    override fun addTag(tag: String) = update { it.copy(tags = it.tags + tag) }
    override fun removeTag(tag: String) = update { it.copy(tags = it.tags - tag) }
    override fun addCategory(name: String) = update { it.copy(categories = it.categories + name) }
    override fun removeCategory(name: String) = update { it.copy(categories = it.categories - name) }
    override fun addWork(id: String) = update { it.copy(ids = it.ids + id) }
    override fun removeWork(id: String) = update { it.copy(ids = it.ids - id) }

    /** 该条目是否已在名单里（界面用来提示「已屏蔽」而不是重复添加）。 */
    override fun isBlocked(type: BlockKind, value: String): Boolean {
        val rules = _state.value
        return when (type) {
            BlockKind.Word -> rules.words.any { it.equals(value, ignoreCase = true) }
            BlockKind.Tag -> rules.tags.any { it.equals(value, ignoreCase = true) }
            BlockKind.Category -> rules.categories.any { it.equals(value, ignoreCase = true) }
            BlockKind.Work -> rules.ids.contains(value)
        }
    }


    private fun update(transform: (BlockRules) -> BlockRules) {
        val next = transform(_state.value)
        write(next)
        _state.value = next
    }

    private fun read(): BlockRules = BlockRules(
        words = backend.blocks(BlockKind.Word),
        tags = backend.blocks(BlockKind.Tag),
        categories = backend.blocks(BlockKind.Category),
        ids = backend.blocks(BlockKind.Work),
    )

    private fun write(rules: BlockRules) {
        backend.replaceBlocks(BlockKind.Word, rules.words)
        backend.replaceBlocks(BlockKind.Tag, rules.tags)
        backend.replaceBlocks(BlockKind.Category, rules.categories)
    }
}
