package com.jmnext.desktop

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 界面语言回退规则。
 *
 * 起因：提交到 AppImage 目录的 PR 被维护者问到「非中文环境能不能默认英文」。
 * 之前不支持的语言会回退到中文，等于德语/法语用户拿到看不懂的界面。
 */
class LocalePickTest {

    @Test
    fun `中文各变体仍然显示中文`() {
        assertEquals("zh-CN", pickLocale("zh_CN.UTF-8"))
        assertEquals("zh-CN", pickLocale("zh-Hans-CN"))
        assertEquals("zh-rTW", pickLocale("zh_TW.UTF-8"))
        assertEquals("zh-rHK", pickLocale("zh_HK"))
        assertEquals("zh-rTW", pickLocale("zh-Hant"))
    }

    @Test
    fun `支持的非中文语言保持原样`() {
        assertEquals("en", pickLocale("en_US.UTF-8"))
        assertEquals("ja", pickLocale("ja_JP.UTF-8"))
        assertEquals("ru", pickLocale("ru_RU"))
        assertEquals("ko", pickLocale("ko_KR.UTF-8"))
    }

    @Test
    fun `不认识的语言回退英文`() {
        assertEquals("en", pickLocale("de_DE.UTF-8"))
        assertEquals("en", pickLocale("fr_FR.UTF-8"))
        assertEquals("en", pickLocale("pt_BR.UTF-8@euro"))
        assertEquals("en", pickLocale("es"))
    }

    @Test
    fun `C 与 POSIX 以及空值都回退英文`() {
        assertEquals("en", pickLocale("C"))
        assertEquals("en", pickLocale("POSIX"))
        assertEquals("en", pickLocale(""))
        assertEquals("en", pickLocale(null))
    }
}
