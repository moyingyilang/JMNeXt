package com.jmnext

import com.jmnext.data.BlockRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 屏蔽规则的总数与空态。
 *
 * 起因：加了「按本子号屏蔽」之后，「我的 → 内容屏蔽」的摘要只加了 words/tags/categories，
 * 漏了 ids —— 只屏蔽本子号的用户会看到「还没有屏蔽任何内容」。
 * 这类"忘了一种规则"的错误交给 [BlockRules.total] 唯一实现点来兜。
 */
class BlockRulesTotalTest {

    @Test
    fun `只屏蔽本子号时不算空`() {
        val rules = BlockRules(ids = setOf("477089"))
        assertFalse(rules.isEmpty)
        assertEquals(1, rules.total)
    }

    @Test
    fun `四种规则一起统计`() {
        val rules = BlockRules(
            words = setOf("作者甲", "作者乙"),
            tags = setOf("ntr"),
            categories = setOf("同人"),
            ids = setOf("477089", "123456"),
        )
        assertEquals(6, rules.total)
        assertFalse(rules.isEmpty)
    }

    @Test
    fun `没有任何规则时为空`() {
        val rules = BlockRules()
        assertTrue(rules.isEmpty)
        assertEquals(0, rules.total)
    }
}
