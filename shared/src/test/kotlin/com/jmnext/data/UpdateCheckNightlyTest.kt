package com.jmnext.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * nightly 通道的版本比较。
 *
 * 背景：nightly 的版本号是 `nightly-20261213-0830-abc1234`，走固定的 rolling tag `nightly`；
 * 它跟正式版（`2.6.0`）不是一条线，拿 [UpdateCheck.isNewer] 去比会得出荒谬结论
 * （例如 nightly 用户被提示"升级"到 2.6.0，或者永远显示已最新）。
 */
class UpdateCheckNightlyTest {

    @Test
    fun `版本号是 nightly 的时间戳格式`() {
        val v = "nightly-20261213-0830-abc1234"
        assertTrue(UpdateCheck.extractNightly(v) == v)
        assertEquals("20261213-0830", UpdateCheck.nightlyStamp(v))
    }

    @Test
    fun `从附件名里也能挖出版本号`() {
        val asset = "JMNeXt-nightly-20261213-0830-abc1234_android.universal.full.tracer.apk"
        assertEquals("nightly-20261213-0830-abc1234", UpdateCheck.extractNightly(asset))
    }

    @Test
    fun `时间更新的 nightly 才算新`() {
        val local = "nightly-20261213-0830-abc1234"
        assertTrue(UpdateCheck.isNightlyNewer("nightly-20261213-0930-def5678", local))
        assertFalse(UpdateCheck.isNightlyNewer("nightly-20261213-0830-def5678", local))
        assertFalse(UpdateCheck.isNightlyNewer("nightly-20261212-2359-def5678", local))
    }

    @Test
    fun `正式版不会被认为是 nightly 更新`() {
        assertFalse(UpdateCheck.isNightlyNewer("2.6.0", "nightly-20261213-0830-abc1234"))
        assertFalse(UpdateCheck.isNightlyNewer("v2.6.0", "nightly-20261213-0830-abc1234"))
    }

    @Test
    fun `nightly 包名判定`() {
        assertTrue(UpdateCheck.isNightlyBuild("com.jmnext.nightly"))
        assertFalse(UpdateCheck.isNightlyBuild("com.jmnext"))
        assertFalse(UpdateCheck.isNightlyBuild("com.jmnext.lite.debug"))
        assertFalse(UpdateCheck.isNightlyBuild(null))
    }

    @Test
    fun `nightly 的附件是 tracer 而不是 release`() {
        assertEquals(
            "JMNeXt-nightly-20261213-0830-abc1234_android.universal.full.tracer.apk",
            UpdateCheck.androidAssetName("nightly-20261213-0830-abc1234", lite = false, nightly = true),
        )
        assertEquals(
            "JMNeXt-2.6.0_android.universal.full.release.apk",
            UpdateCheck.androidAssetName("v2.6.0", lite = false, nightly = false),
        )
    }
}
