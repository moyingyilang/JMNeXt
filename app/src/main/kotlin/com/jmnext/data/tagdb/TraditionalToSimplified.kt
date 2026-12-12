package com.jmnext.data.tagdb

import android.content.Context
import java.io.File

/**
 * 繁→简单字表（`app/src/main/assets/tag_t2s.tsv`，4307 条，约 30 KB）。
 *
 * 为什么 App 侧也要一份：服务端同一个概念会有「NTR / ntr」「凌辱 / 淩辱」这类
 * 大小写与异体写法，标签库的 canonical 是**源站原样**，查译名时要先归一化才能命中。
 * 表来自 OpenCC 词表导出的单字对照，随包走，不联网。
 */
class TraditionalToSimplified private constructor(private val map: CharArray) {

    fun convert(s: String): String {
        val out = StringBuilder(s.length)
        for (ch in s) {
            val idx = (ch.code - MIN).let { if (it in 0 until SPAN) it else -1 }
            val mapped = if (idx >= 0) map[idx] else '\u0000'
            out.append(if (mapped == '\u0000') ch else mapped)
        }
        return out.toString()
    }

    companion object {
        private const val MIN = 0x2E80
        private const val SPAN = 0xA000 - MIN

        fun load(context: Context): TraditionalToSimplified {
            val map = CharArray(SPAN)
            runCatching {
                context.assets.open("tag_t2s.tsv").bufferedReader().useLines { lines ->
                    lines.forEach { line ->
                        if (line.isBlank() || line.startsWith("#")) return@forEach
                        val tab = line.indexOf('\t')
                        if (tab <= 0 || tab + 1 >= line.length) return@forEach
                        val from = line[0]
                        val to = line[tab + 1]
                        val idx = from.code - MIN
                        if (idx in 0 until SPAN) map[idx] = to
                    }
                }
            }
            return TraditionalToSimplified(map)
        }
    }
}
