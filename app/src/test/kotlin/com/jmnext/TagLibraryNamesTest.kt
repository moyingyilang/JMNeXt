package com.jmnext

import com.jmnext.data.tagdb.TagLibraryStore
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 标签显示名解析的兜底行为：查不到必须原样返回，绝不能把标签吃掉。
 * （界面上宁可直接显示源站原文，也不能出现空标签。）
 */
class TagLibraryNamesTest {

    private val names = TagLibraryStore.Names(
        exact = mapOf("過膝襪" to "过膝袜", "NTR" to "NTR"),
        normalized = mapOf("过膝袜" to "过膝袜", "ntr" to "NTR", "凌辱" to "凌辱"),
        normalize = { raw ->
            // 测试里用最小实现：小写 + 一个异体字折叠
            raw.lowercase().replace("淩", "凌")
        },
    )

    @Test
    fun `精确命中用译名`() {
        assertEquals("过膝袜", names.display("過膝襪"))
    }

    @Test
    fun `大小写归一后命中`() {
        assertEquals("NTR", names.display("ntr"))
    }

    @Test
    fun `异体字归一后命中`() {
        assertEquals("凌辱", names.display("淩辱"))
    }

    @Test
    fun `查不到就返回原文`() {
        assertEquals("某个没收录的标签", names.display("某个没收录的标签"))
    }

    @Test
    fun `空串不崩`() {
        assertEquals("", names.display(""))
    }

    @Test
    fun `空词库等于恒等函数`() {
        assertEquals("巨乳", TagLibraryStore.Names.EMPTY.display("巨乳"))
    }
}
