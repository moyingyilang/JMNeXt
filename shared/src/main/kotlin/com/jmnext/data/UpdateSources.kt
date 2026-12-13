package com.jmnext.data

/**
 * 检查更新用到的 GitHub 镜像源。
 *
 * 背景：`api.github.com` 与 `github.com` 在部分网络下不可达（DNS 污染 / 连接被重置），
 * 而更新检查是低频操作，走公共代理完全够用。此前候选列表硬编码在 [com.jmnext.data.UpdateFetcher]
 * 里、用户改不了也看不到用的是哪条，全部失败时还静默当作"没更新"。
 *
 * 这里只放**纯数据与拼装逻辑**（不带 Android 依赖），Android 与桌面端都能用。
 * 代理只透传 GET，因此 API、发布页、附件下载链接都可以走同一个前缀。
 */
object UpdateSources {

    /** 一条源。[prefix] 为空表示直连 Github；否则把原始 URL 直接拼在后面。 */
    data class Mirror(val id: String, val label: String, val prefix: String)

    const val AUTO = "auto"
    const val OFFICIAL = "official"

    /**
     * 内置源。顺序即"自动"模式的尝试顺序。
     *
     * 这些公共代理哪天挂了是常态，所以**必须允许用户在设置里换**，不能只有一份写死的表。
     */
    val builtin: List<Mirror> = listOf(
        Mirror(AUTO, "自动（官方优先）", ""),
        Mirror(OFFICIAL, "官方 GitHub", ""),
        Mirror("ghfast", "ghfast.top", "https://ghfast.top/"),
        Mirror("ghproxy", "ghproxy.net", "https://ghproxy.net/"),
        Mirror("mirror-ghproxy", "mirror.ghproxy.com", "https://mirror.ghproxy.com/"),
        Mirror("gh-proxy", "gh-proxy.com", "https://gh-proxy.com/"),
    )

    fun byId(id: String?): Mirror =
        builtin.firstOrNull { it.id == id } ?: builtin.first()

    /** 把一个原始 Github URL 套上所选源的代理前缀。 */
    fun proxied(url: String, mirrorId: String?): String {
        val m = byId(mirrorId)
        if (m.prefix.isEmpty() || url.startsWith(m.prefix)) return url
        return m.prefix + url
    }

    /**
     * 发布页候选（不经过 API）：`github.com/REPO/releases/latest` 会 302 到带 tag 的地址。
     *
     * 为什么需要这条路：GitHub API 对共享出口 IP 有很紧的限流（实测国内出口经常 403
     * "rate limit exceeded"），而 releases/latest 这个网页跳转几乎不限流，302 的
     * Location 里就带着版本号。多个公共代理也支持透传这个跳转。
     */
    fun webCandidates(repo: String, sourceId: String?): List<String> {
        val web = "https://github.com/$repo/releases/latest"
        val proxies = builtin.filter { it.prefix.isNotEmpty() }.map { it.prefix + web }
        return when (byId(sourceId).id) {
            AUTO -> listOf(web) + proxies
            OFFICIAL -> listOf(web)
            else -> {
                val chosen = byId(sourceId).prefix + web
                listOf(chosen, web) + proxies.filter { it != chosen }
            }
        }
    }

    /**
     * 指定 tag 的 API 候选（nightly 通道用：tag 固定是 `nightly`）。
     */
    fun apiCandidatesForTag(repo: String, tag: String, sourceId: String?): List<String> {
        val official = "https://api.github.com/repos/$repo/releases/tags/$tag"
        val proxies = builtin.filter { it.prefix.isNotEmpty() }.map { it.prefix + official }
        return when (val id = byId(sourceId).id) {
            AUTO -> listOf(official) + proxies
            OFFICIAL -> listOf(official)
            else -> {
                val chosen = byId(id).prefix + official
                listOf(chosen, official) + proxies.filter { it != chosen }
            }
        }
    }

    /**
     * API 候选地址，按尝试顺序。
     *
     * - `auto`：官方优先，再依次试各个代理；
     * - `official`：只试官方（用户明确要求"别用镜像"时）；
     * - 其它：所选代理优先，失败后回落官方与其余代理。
     */
    fun apiCandidates(repo: String, sourceId: String?): List<String> {
        val official = "https://api.github.com/repos/$repo/releases/latest"
        val proxies = builtin.filter { it.prefix.isNotEmpty() }.map { it.prefix + official }
        return when (val id = byId(sourceId).id) {
            AUTO -> listOf(official) + proxies
            OFFICIAL -> listOf(official)
            else -> {
                val chosen = byId(id).prefix + official
                listOf(chosen, official) + proxies.filter { it != chosen }
            }
        }
    }
}
