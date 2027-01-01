package com.jmnext.data.prefs

import com.jmnext.ui.theme.ThemeStyle
import com.haooz.nexioui.material.NexioMaterialLevel
import com.jmnext.ui.theme.MotionStyle
import com.jmnext.ui.components.GlassQuality
import com.jmnext.ui.UiOptions
import com.jmnext.data.remote.JmJson
import com.jmnext.data.home.HomeConfig
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

/** 主题模式。默认跟随系统 —— 与博客首次访问的行为一致。 */
enum class ThemeMode { System, Light, Dark }

/**
 * 阅读器的浏览形态。
 *
 * 两种都在官方 Web 端存在：默认是纵向连续流，另有一个 Swiper 横向翻页模式
 * （`Read.tsx` 里的 `SwiperSlide` + `onSlideChange`）。长条页漫画更适合连续滚动，
 * 单页构图的作品更适合横向翻页，因此做成用户可切换而不是替他决定。
 */

/**
 * 本地偏好。
 *
 * 用 SharedPreferences 而不是 DataStore：只有两个键、没有并发写入，
 * 为它引入一个额外的依赖与 Flow 包装并不划算。写操作都是 apply()（异步落盘）。
 */
class AppPrefs(private val sp: KeyValueStore) {

    var themeMode: ThemeMode
        get() = runCatching { ThemeMode.valueOf(sp.getString(KEY_THEME, null) ?: "") }
            .getOrDefault(ThemeMode.System)
        set(value) = sp.putString(KEY_THEME, value.name)

    /**
     * 界面风格。
     *
     * 默认 [ThemeStyle.Default]（2.7.0 起是 Nexio，WindowGlass/Miuix 已合并）。
     * 四套风格见 [ThemeStyle]：它们换的不只是配色，还有圆角、表面工艺、字重与动效。
     */
    var themeStyle: ThemeStyle
        get() = ThemeStyle.fromName(sp.getString(KEY_STYLE, null))
        set(value) = sp.putString(KEY_STYLE, value.name)

    /** 是否启用 Material You 动态取色。默认关闭，理由见 JmTheme 的注释。 */
    var dynamicColor: Boolean
        get() = sp.getBoolean(KEY_DYNAMIC, false)
        set(value) = sp.putBoolean(KEY_DYNAMIC, value)

    // ---- 1.4.0 的五个可选项。默认全部关闭 / 取标准档，升级不动任何人的界面 ----

    /** 悬浮底栏：底栏浮在内容之上（胶囊形），而不是贴底的一条。 */
    var floatingBottomBar: Boolean
        get() = sp.getBoolean(KEY_FLOATING_BAR, false)
        set(value) = sp.putBoolean(KEY_FLOATING_BAR, value)

    /** 莫奈取色套用到模糊：用动态取色派生的色相给模糊层上色。 */
    var monetBlur: Boolean
        get() = sp.getBoolean(KEY_MONET_BLUR, false)
        set(value) = sp.putBoolean(KEY_MONET_BLUR, value)

    /** 通透模式：玻璃不覆盖底色、只留模糊；同时打开文字阴影保证可读。 */
    var ultraTranslucent: Boolean
        get() = sp.getBoolean(KEY_ULTRA_TRANSLUCENT, false)
        set(value) = sp.putBoolean(KEY_ULTRA_TRANSLUCENT, value)

    /**
     * 连载更新提醒（1.5.3）：**可选、默认关**。
     *
     * 打开后每半天左右让系统挑个合适时机检查一次"你追的有没有更新"，
     * 有变化才发一条通知（指纹去重，见 [com.jmnext.data.SerialNotify]）。
     */
    var serialNotify: Boolean
        get() = sp.getBoolean(KEY_SERIAL_NOTIFY, false)
        set(value) = sp.putBoolean(KEY_SERIAL_NOTIFY, value)

    /** 上次通知时的未读通知数；只有它变多才再提醒，避免同一批更新被反复通知。 */
    var serialNotifySeen: Int
        get() = sp.getInt(KEY_SERIAL_NOTIFY_SEEN, 0)
        set(value) = sp.putInt(KEY_SERIAL_NOTIFY_SEEN, value)

    /**
     * 随机推荐页的版式（1.5.6）：网格 / 封面加详情的列表。
     *
     * 存成字符串而不是序号：以后加版式时旧值仍然可读，不会因为序号移位而错乱。
     */
    var randomLayout: String
        get() = sp.getString(KEY_RANDOM_LAYOUT, "grid") ?: "grid"
        set(value) = sp.putString(KEY_RANDOM_LAYOUT, value)

    /** 收藏标签统计的缓存（1.5.6）：JSON，含统计时间与标签计数。 */
    var favoriteTagsJson: String?
        get() = sp.getString(KEY_FAVORITE_TAGS, null)
        set(value) = sp.putString(KEY_FAVORITE_TAGS, value)

    /** 动效性格：标准 / Plasma。 */
    var motionStyle: MotionStyle
        get() = MotionStyle.fromName(sp.getString(KEY_MOTION_STYLE, null))
        set(value) = sp.putString(KEY_MOTION_STYLE, value.name)

    /**
     * 玻璃质量：高 / 中 / 关。
     *
     * 存 name 而不是序号：以后调整档位顺序时，老用户的设置不会串档。
     * 读到未知值时退回中档（默认），不让界面因为一个脏值退化成关。
     */
    var glassQuality: GlassQuality
        get() = runCatching {
            GlassQuality.valueOf(sp.getString(KEY_GLASS_QUALITY, null) ?: GlassQuality.Medium.name)
        }.getOrDefault(GlassQuality.Medium)
        set(value) = sp.putString(KEY_GLASS_QUALITY, value.name)

    /**
     * NexioUI 玻璃材质档：柔光 / 液态 / 清透磨砂 / 无玻璃。
     *
     * 与旧的「玻璃质量」正交：那个控制本应用 haze 的采样档，这个控制 NexioUI SoftGlass 的
     * 材质预设（折射、方向光、模糊）。存 name，避免枚举顺序变化串档。
     */
    var nexioGlassLevel: NexioMaterialLevel
        get() = runCatching {
            NexioMaterialLevel.valueOf(sp.getString(KEY_NEXIO_GLASS, null) ?: NexioMaterialLevel.Soft.name)
        }.getOrDefault(NexioMaterialLevel.Soft)
        set(value) = sp.putString(KEY_NEXIO_GLASS, value.name)

    /**
     * 五个可选项作为一个整体读写。
     *
     * 这样设置页只需要一个 `UiOptions + onUiOptionsChange`，而不是五个开关各配一对回调；
     * 也让「新增一个开关」不必再改一遍四处函数签名。
     */
    var uiOptions: UiOptions
        get() = UiOptions(
            floatingBottomBar = floatingBottomBar,
            monetBlur = monetBlur,
            ultraTranslucent = ultraTranslucent,
            motionStyle = motionStyle,
            glassQuality = glassQuality,
            loadingAnim = loadingAnim,
            homeLayout = homeLayout,
        )
        set(value) {
            floatingBottomBar = value.floatingBottomBar
            monetBlur = value.monetBlur
            ultraTranslucent = value.ultraTranslucent
            motionStyle = value.motionStyle
            glassQuality = value.glassQuality
            loadingAnim = value.loadingAnim
            homeLayout = value.homeLayout
        }

    /**
     * 搜索历史，最近的在前。
     *
     * 官方同样把搜索历史放本地（localStorage 的 `search` 键）。这里限制 20 条：
     * 历史是为了快速重搜近期的词，无限增长只会让列表变成需要滚动才能用的负担。
     */
    var searchHistory: List<String>
        get() = runCatching {
            JmJson.decodeFromString(
                historySerializer,
                sp.getString(KEY_SEARCH_HISTORY, null) ?: "[]",
            )
        }.getOrDefault(emptyList())
        set(value) = sp.putString(
                KEY_SEARCH_HISTORY,
                JmJson.encodeToString(historySerializer, value.take(SEARCH_HISTORY_LIMIT)),
            )

    /** 记一条搜索词：已存在则提到最前，避免重复项把列表挤满。 */
    fun addSearchHistory(query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        searchHistory = listOf(q) + searchHistory.filterNot { it.equals(q, ignoreCase = true) }
    }

    fun clearSearchHistory() {
        searchHistory = emptyList()
    }

    /** 阅读器浏览形态，默认纵向连续滚动。 */
    var readerMode: ReaderMode
        get() = runCatching { ReaderMode.valueOf(sp.getString(KEY_READER_MODE, null) ?: "") }
            .getOrDefault(ReaderMode.Scroll)
        set(value) = sp.putString(KEY_READER_MODE, value.name)

    /**
     * 漫画图渲染模式（彩色 / 黑白 / 墨水屏）。默认彩色 —— 升级不动任何人的画面。
     *
     * 只影响漫画画面，不影响界面配色：墨水屏设备的痛点在图不在壳，
     * 把整个界面也弄灰反而更难辨认层级。
     */
    var comicRenderMode: ComicRenderMode
        get() = ComicRenderMode.fromName(sp.getString(KEY_COMIC_RENDER, null))
        set(value) = sp.putString(KEY_COMIC_RENDER, value.name)

    /**
     * 检查更新用的源（2.3.3）。
     *
     * 取值是 [com.jmnext.data.UpdateSources] 里的 id：`auto` / `official` / 各镜像。
     * 存字符串而不是枚举索引，是为了以后加源、删源都不用迁移。
     */
    /** 桌面图标（2.3.3）：取值见 [com.jmnext.data.AppIcon]。 */
    var appIcon: String
        get() = sp.getString(KEY_APP_ICON, null) ?: com.jmnext.data.AppIcon.OrangeDark.id
        set(value) = sp.putString(KEY_APP_ICON, value)

    /** 2.5.0：是否参与标签采集（默认关）。 */
    var tagHarvest: Boolean
        get() = sp.getBoolean(KEY_TAG_HARVEST, false) ?: false
        set(value) = sp.putBoolean(KEY_TAG_HARVEST, value)

    /** 2.5.0：上传方式：`manual` / `immediate` / `daily`。 */
    var tagUploadMode: String
        get() = sp.getString(KEY_TAG_UPLOAD_MODE, null) ?: "manual"
        set(value) = sp.putString(KEY_TAG_UPLOAD_MODE, value)

    /** 2.5.0：随机生成的去重码（不是设备指纹），只用于识别重复提交。 */
    var tagDeviceCode: String
        get() = sp.getString(KEY_TAG_DEVICE_CODE, null)
            ?: java.util.UUID.randomUUID().toString().also { sp.putString(KEY_TAG_DEVICE_CODE, it) }
        set(value) = sp.putString(KEY_TAG_DEVICE_CODE, value)

    /** 上一次自动上传的时间戳（毫秒），用于限制立即上传的频率。 */
    var tagLastUploadAt: Long
        get() = sp.getLong(KEY_TAG_LAST_UPLOAD, 0L) ?: 0L
        set(value) = sp.putLong(KEY_TAG_LAST_UPLOAD, value)

    /** 2.5.0：贡献包上传地址（默认官方 Worker）。 */
    var tagUploadUrl: String
        get() = sp.getString(KEY_TAG_UPLOAD_URL, null)
            ?: "https://jmnext-tag-inbox.jmnext-tagdata.workers.dev/v1/upload"
        set(value) = sp.putString(KEY_TAG_UPLOAD_URL, value)

    /** 下载器选择（2.4.0）：`system` 交给系统 DownloadManager，`builtin` 走应用内队列。 */
    var downloadEngine: String
        get() = sp.getString(KEY_DOWNLOAD_ENGINE, null) ?: "system"
        set(value) = sp.putString(KEY_DOWNLOAD_ENGINE, value)

    /** 首页自定义栏目与内置区块开关（2.6.3）。 */
    var homeConfig: HomeConfig
        get() = runCatching {
            JmJson.decodeFromString(HomeConfig.serializer(), sp.getString(KEY_HOME_CONFIG, null) ?: "{}")
        }.getOrDefault(HomeConfig())
        set(value) = sp.putString(KEY_HOME_CONFIG, JmJson.encodeToString(HomeConfig.serializer(), value))

    var homeLayout: com.jmnext.ui.HomeLayout
        get() = runCatching {
            com.jmnext.ui.HomeLayout.valueOf(sp.getString(KEY_HOME_LAYOUT, null) ?: "")
        }.getOrDefault(com.jmnext.ui.HomeLayout.Bento)
        set(value) = sp.putString(KEY_HOME_LAYOUT, value.name)

    var loadingAnim: com.jmnext.ui.components.LoadingAnim
        get() = runCatching {
            com.jmnext.ui.components.LoadingAnim.valueOf(sp.getString(KEY_LOADING_ANIM, null) ?: "")
        }.getOrDefault(com.jmnext.ui.components.LoadingAnim.Classic)
        set(value) = sp.putString(KEY_LOADING_ANIM, value.name)

    var updateSource: String
        get() = sp.getString(KEY_UPDATE_SOURCE, null) ?: com.jmnext.data.UpdateSources.AUTO
        set(value) = sp.putString(KEY_UPDATE_SOURCE, value)

    private companion object {
        val historySerializer = ListSerializer(String.serializer())

        const val KEY_THEME = "theme_mode"
        const val KEY_STYLE = "theme_style"
        const val KEY_DYNAMIC = "dynamic_color"
        const val KEY_FLOATING_BAR = "floating_bottom_bar"
        const val KEY_MONET_BLUR = "monet_blur"
        const val KEY_ULTRA_TRANSLUCENT = "ultra_translucent"
        const val KEY_MOTION_STYLE = "motion_style"
        const val KEY_GLASS_QUALITY = "glass_quality"
        const val KEY_NEXIO_GLASS = "nexio_glass_level"
        const val KEY_FAVORITE_TAGS = "favorite_tags_v1"
        const val KEY_RANDOM_LAYOUT = "random_layout"
        const val KEY_SERIAL_NOTIFY = "serial_notify"
        const val KEY_SERIAL_NOTIFY_SEEN = "serial_notify_seen"
        const val KEY_READER_MODE = "reader_mode"
        const val KEY_COMIC_RENDER = "comic_render_mode"
        const val KEY_SEARCH_HISTORY = "search_history"
        const val KEY_UPDATE_SOURCE = "update_source"
        const val KEY_LOADING_ANIM = "loading_anim"
        const val KEY_HOME_LAYOUT = "home_layout"
        const val KEY_HOME_CONFIG = "home_config"
        const val KEY_DOWNLOAD_ENGINE = "download_engine"
        const val KEY_TAG_HARVEST = "tag_harvest"
        const val KEY_TAG_UPLOAD_URL = "tag_upload_url"
        const val KEY_TAG_UPLOAD_MODE = "tag_upload_mode"
        const val KEY_TAG_DEVICE_CODE = "tag_device_code"
        const val KEY_TAG_LAST_UPLOAD = "tag_last_upload"
        const val KEY_APP_ICON = "app_icon"
        const val SEARCH_HISTORY_LIMIT = 20
    }
}
