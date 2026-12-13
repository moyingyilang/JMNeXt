package com.jmnext

import com.jmnext.data.CountFormat
import org.junit.Assert.assertEquals
import org.junit.Test

class CountFormatTest {

    @Test
    fun `一万以下原样显示`() {
        assertEquals("0", CountFormat.short(0))
        assertEquals("999", CountFormat.short(999))
        assertEquals("9999", CountFormat.short(9999))
    }

    @Test
    fun `一万起用万`() {
        assertEquals("1万", CountFormat.short(10_000))
        assertEquals("1.2万", CountFormat.short(12_300))
        assertEquals("18万", CountFormat.short(180_043))
        assertEquals("5762", CountFormat.short(5762))
    }

    @Test
    fun `一亿起用亿`() {
        assertEquals("1亿", CountFormat.short(100_000_000))
        assertEquals("1.2亿", CountFormat.short(123_456_789))
    }

    @Test
    fun `四舍五入到一位小数`() {
        assertEquals("1.1万", CountFormat.short(10_500))
        assertEquals("1.5万", CountFormat.short(14_999))
        assertEquals("1.5万", CountFormat.short(15_000))
    }
}
