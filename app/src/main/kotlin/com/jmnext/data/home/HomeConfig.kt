package com.jmnext.data.home

import kotlinx.serialization.Serializable

/**
 * 用户自定义的首页栏目。
 *
 * 只持久化"查询条件"，不持久化结果：首页每次刷新时用现有搜索/追更接口重新取，
 * 这样栏目内容会跟着服务端更新，也不会把缓存的旧列表带进新版本。
 *
 * kind:
 *  - search   走搜索接口，query + searchType + order
 *  - tracking 走追更接口（需要登录）
 */
@Serializable
data class HomeSectionConfig(
    val id: String,
    val title: String,
    val kind: String = KIND_SEARCH,
    val query: String = "",
    val searchType: String = "site",
    val order: String = "",
) {
    companion object {
        const val KIND_SEARCH = "search"
        const val KIND_TRACKING = "tracking"
    }
}

/**
 * 首页配置。除了自定义栏目，还可以关掉内置的 Bento / 推荐分区 / 最新上架，
 * 给用户一个真正"只看我想看的"的首页。
 */
@Serializable
data class HomeConfig(
    val sections: List<HomeSectionConfig> = emptyList(),
    val showBento: Boolean = true,
    val showRecommend: Boolean = true,
    val showLatest: Boolean = true,
)
