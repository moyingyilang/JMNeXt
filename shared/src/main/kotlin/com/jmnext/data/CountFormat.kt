package com.jmnext.data

/**
 * 把计数换成「人一眼能读完」的形式。
 *
 * 详情页之前直接印原始数字（点赞 180043、评论 2825），四个以上的位数需要用户自己数零。
 * 这里按中文习惯用「万/亿」，小于一万保持原样（2, 5, 999 这种不需要单位）。
 */
object CountFormat {

    /** 180043 → "18.0万"；5762 → "5762"；123456789 → "1.2亿"。 */
    fun short(count: Int): String {
        val n = count.toLong()
        return when {
            n >= 100_000_000L -> oneDecimal(n, 100_000_000L, "亿")
            n >= 10_000L -> oneDecimal(n, 10_000L, "万")
            else -> n.toString()
        }
    }

    private fun oneDecimal(n: Long, unit: Long, suffix: String): String {
        // 四舍五入到一位小数，并且去掉多余的 ".0" 之外的尾零：1.20 万 → 1.2 万
        val tenths = (n * 10 + unit / 2) / unit
        val whole = tenths / 10
        val frac = tenths % 10
        return if (frac == 0L) "$whole$suffix" else "$whole.$frac$suffix"
    }
}
