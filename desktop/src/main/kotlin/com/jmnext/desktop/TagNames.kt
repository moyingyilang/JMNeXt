package com.jmnext.desktop

import androidx.compose.runtime.mutableStateOf
import java.io.File
import java.net.HttpURLConnection
import java.net.URI

/**
 * 桌面端的标签译名（与 Android 同一份数据，来自 jmnext-tagdb 的 Release）。
 *
 * 桌面端没有 JDBC 驱动，读不了 `jm.sqlite3`，所以上游额外放了 `jm-names.tsv`
 * （两列：canonical<TAB>中文名，约 10 KB）。这里下载它、缓存到用户目录，构建内存映射。
 *
 * 只影响**显示**：点标签搜索、屏蔽、标星仍然用源站原始字符串。
 */
object TagNames {

    private const val URL =
        "https://github.com/moyingyilang/jmnext-tagdb/releases/latest/download/jm-names.tsv"

    private val map = mutableStateOf<Map<String, String>>(emptyMap())
    private var t2s: CharArray? = null
    private val cacheFile: File by lazy {
        File(System.getProperty("user.home"), ".jmnext/tag-names.tsv")
    }

    /** 读缓存 → 启动即可用；随后异步刷新。 */
    fun loadCached() {
        t2s = runCatching { loadT2s() }.getOrNull()
        runCatching {
            if (cacheFile.isFile) map.value = parse(cacheFile.readLines())
        }
    }

    /** 拉最新译名表（10 KB）。失败静默，继续用缓存。 */
    fun refresh(onDone: (Boolean) -> Unit = {}) {
        Thread {
            val ok = runCatching {
                val text = download()
                if (text.isBlank()) error("空响应")
                cacheFile.parentFile?.mkdirs()
                cacheFile.writeText(text)
                map.value = parse(text.lines())
                true
            }.getOrDefault(false)
            onDone(ok)
        }.apply { isDaemon = true; name = "tag-names" }.start()
    }

    /** 原始标签 → 显示名；查不到原样返回。 */
    fun display(raw: String): String {
        if (raw.isEmpty()) return raw
        map.value[raw]?.let { return it }
        val norm = normalize(raw)
        map.value[norm]?.let { return it }
        return raw
    }

    private fun normalize(s: String): String {
        val lower = s.lowercase()
        if (lower.all { it.code < 0x2E80 }) return lower
        val table = t2s ?: return lower
        val out = StringBuilder(lower.length)
        for (ch in lower) {
            val idx = ch.code - 0x2E80
            val mapped = if (idx in table.indices) table[idx] else '\u0000'
            out.append(if (mapped == '\u0000') ch else mapped)
        }
        return out.toString()
    }

    private fun parse(lines: List<String>): Map<String, String> {
        val out = HashMap<String, String>(lines.size * 2)
        for (line in lines) {
            if (line.isBlank() || line.startsWith("#")) continue
            val tab = line.indexOf('\t')
            if (tab <= 0 || tab + 1 >= line.length) continue
            out[line.substring(0, tab)] = line.substring(tab + 1).trim()
        }
        return out
    }

    private fun download(): String {
        var conn: HttpURLConnection? = null
        return try {
            conn = URI(URL).toURL().openConnection() as HttpURLConnection
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", "jmnext-desktop")
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            conn.inputStream.bufferedReader().readText()
        } finally {
            conn?.disconnect()
        }
    }

    /** 繁→简单字表：放在 desktop 的 resources 里（与 Android assets 同一份）。 */
    private fun loadT2s(): CharArray {
        val table = CharArray(0xA000 - 0x2E80)
        val stream = TagNames::class.java.classLoader.getResourceAsStream("tag_t2s.tsv")
            ?: return table
        stream.bufferedReader().useLines { lines ->
            lines.forEach { line ->
                if (line.isBlank() || line.startsWith("#")) return@forEach
                val tab = line.indexOf('\t')
                if (tab <= 0 || tab + 1 >= line.length) return@forEach
                val idx = line[0].code - 0x2E80
                if (idx in table.indices) table[idx] = line[tab + 1]
            }
        }
        return table
    }
}
