package com.jmnext.data.remote.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * 标签字段的容错解析：服务端有数组、逗号串、换行串三种形态，
 * 甚至会把多条标签塞进数组的同一个元素里。历史上因此收进过
 * `"大屁股,大胸,..."` 与 `"冒險\n後宮"` 这种整条脏标签，这里锁住行为。
 */
class FlexStringListTest {

    @Serializable
    private data class Box(
        @Serializable(with = FlexStringList::class) val tags: List<String> = emptyList(),
    )

    private fun parse(raw: String): List<String> =
        Json.decodeFromString<Box>("""{"tags":$raw}""").tags

    @Test
    fun `逗号串按逗号拆开`() {
        assertEquals(listOf("巨乳", "中出"), parse(""""巨乳,中出""""))
    }

    @Test
    fun `换行串按换行拆开`() {
        assertEquals(listOf("冒险", "后宫"), parse(""""冒险\n后宫""""))
    }

    @Test
    fun `数组元素里的逗号也要拆开`() {
        assertEquals(
            listOf("大屁股", "大胸", "口交"),
            parse("""["大屁股,大胸,口交"]"""),
        )
    }

    @Test
    fun `数组与字符串混合、去空白、丢空串`() {
        assertEquals(
            listOf("a", "b", "c"),
            parse("""[" a , b ", "c", ""]"""),
        )
    }

    @Test
    fun `空数组与 null 都返回空列表`() {
        assertEquals(emptyList(), parse("[]"))
        assertEquals(emptyList(), parse("null"))
    }
}
