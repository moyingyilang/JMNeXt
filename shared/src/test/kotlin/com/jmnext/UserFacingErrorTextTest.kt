package com.jmnext

import com.jmnext.data.remote.userFacingErrorText
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 失败原因的用户可见文案。
 *
 * 实测详情页超时后直接显示 `Timed out waiting for 20000 ms`——英文、还带毫秒数。
 * 这里锁住三条规则：超时说人话、中文 message 原样用、英文一律不展示。
 */
class UserFacingErrorTextTest {

    @Test
    fun `协程超时说中文`() = runBlocking {
        // TimeoutCancellationException 的构造器是 internal，只能在协程里真跑一次超时拿到它
        val t = runCatching {
            kotlinx.coroutines.withTimeout(30) { kotlinx.coroutines.delay(500) }
        }.exceptionOrNull()!!
        assertEquals("加载超时，请重试", userFacingErrorText(t))
    }

    @Test
    fun `中文 message 原样保留`() {
        val t = RuntimeException("服务端暂时出错（500）")
        assertEquals("服务端暂时出错（500）", userFacingErrorText(t))
    }

    @Test
    fun `纯英文异常不展示给用户`() {
        val t = RuntimeException("java.io.IOException: unexpected end of stream")
        val text = userFacingErrorText(t)!!
        assertTrue(text.any { it.code > 127 })
    }

    @Test
    fun `IOException 走网络文案`() {
        assertEquals("网络不可用：解析不到服务器地址", userFacingErrorText(java.net.UnknownHostException("x")))
        assertTrue(userFacingErrorText(IOException("boom"))!!.any { it.code > 127 })
    }

    @Test
    fun `没有异常就没有文案`() {
        assertNull(userFacingErrorText(null))
    }
}
