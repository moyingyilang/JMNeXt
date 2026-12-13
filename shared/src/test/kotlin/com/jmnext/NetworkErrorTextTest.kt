package com.jmnext

import com.jmnext.data.remote.networkErrorText
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * 网络错误的用户可见文案。
 *
 * 之前界面直接显示底层异常：
 * `网络请求失败：Unable to resolve host "www.cdngwc.club": No address associated with hostname`
 * —— 英文、三行、还带内部域名。这里锁定「说人话」的映射不发散。
 */
class NetworkErrorTextTest {

    @Test
    fun `DNS 解析失败说网络不可用`() {
        val t = UnknownHostException("Unable to resolve host \"www.cdngwc.club\": No address associated with hostname")
        assertEquals("网络不可用：解析不到服务器地址", networkErrorText(t))
    }

    @Test
    fun `超时提示重试`() {
        assertEquals("连接超时，请稍后重试", networkErrorText(SocketTimeoutException("timeout")))
    }

    @Test
    fun `连不上提示检查网络`() {
        assertEquals("连不上服务器，请检查网络", networkErrorText(ConnectException("Connection refused")))
    }

    @Test
    fun `未分类异常也不把英文原文丢给用户`() {
        val text = networkErrorText(RuntimeException("java.io.IOException: unexpected end of stream"))
        assertFalse(text.contains("IOException"))
        assertEquals("网络请求失败", text)
    }
}
