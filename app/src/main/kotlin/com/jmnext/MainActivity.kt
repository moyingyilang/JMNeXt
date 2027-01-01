package com.jmnext

import com.jmnext.data.prefs.SharedPrefsKeyValueStore
import com.jmnext.data.wallpaper.WallpaperState
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jmnext.ui.LocalTagBlocker
import com.jmnext.ui.LocalTagDisplay
import com.jmnext.data.prefs.AppPrefs
import com.jmnext.data.prefs.ThemeMode
import com.jmnext.data.wallpaper.WallpaperMode
import com.jmnext.ui.JmNavHost
import com.jmnext.ui.UiOptions
import com.jmnext.ui.LocalRepository
import com.jmnext.ui.LocalWallpaper
import com.jmnext.ui.LocalWallpaperStore
import com.jmnext.ui.components.AmbientBackdrop
import com.jmnext.ui.theme.JmTheme
import com.jmnext.ui.theme.ThemeStyle
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.material.NexioMaterialLevel
import com.jmnext.ui.DevVerificationWarning
import com.jmnext.BuildConfig
import com.jmnext.ui.DevVerificationWarningDialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 唯一的 Activity。所有界面都是 Compose，导航交给 [JmNavHost]。
 *
 * 主题偏好用 Compose 状态托管（初值来自 SharedPreferences），
 * 而不是每帧去读磁盘 —— 切换时先改状态、再异步落盘。
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val prefs = AppPrefs(SharedPrefsKeyValueStore(this, "jm_prefs"))
        // lite 没有 Nexio / 玻璃风格，强制关闭软玻璃材质；full 恢复用户上次选择。
        NexioMaterial.level = if (com.jmnext.LiteFeatures.ENABLED) {
            NexioMaterialLevel.None
        } else {
            prefs.nexioGlassLevel
        }
        val app = application as JmApp
        val repository = app.repository
        val wallpaperStore = app.wallpaperStore

        setContent {
            // 2026/2027 起认证设备会拦截未做开发者认证的 App：每个新版本首次启动提示一次。
            // 弹窗是项目自己的 Compose 组件，跟随 JmTheme 配色。
            var showDevWarn by remember {
                mutableStateOf(DevVerificationWarning.shouldShow(this, BuildConfig.VERSION_CODE))
            }
            var themeMode by remember { mutableStateOf(prefs.themeMode) }
            var dynamicColor by remember { mutableStateOf(prefs.dynamicColor) }
            var readerMode by remember { mutableStateOf(prefs.readerMode) }
            var themeStyle by remember { mutableStateOf(prefs.themeStyle) }
            var uiOptions by remember { mutableStateOf(prefs.uiOptions) }
            val wallpaper by wallpaperStore.state.collectAsStateWithLifecycle()
            // 标签库译名：只影响显示。每次启动带 If-None-Match 检查一次（没变就是 304）。
            val tagNames by app.tagLibrary.names.collectAsStateWithLifecycle()
            // 列表卡片长按菜单（全局一致的「屏蔽本作 / 屏蔽作者」入口）
            var comicActionItem by remember { mutableStateOf<com.jmnext.data.remote.dto.ListItem?>(null) }
            val comicActions = remember {
                com.jmnext.ui.ComicActions { comicActionItem = it }
            }
            LaunchedEffect(Unit) { app.tagLibrary.syncOnLaunch() }

            val systemDark = isSystemInDarkTheme()
            val isDark = when (themeMode) {
                ThemeMode.System -> systemDark
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
            }

            // 第一次需要壁纸时取一张。用 url 是否为空做键：取到之后这个副作用就不再触发，
            // 换图由设置页的「换一张」或下面的定时器负责
            LaunchedEffect(wallpaper.mode, wallpaper.url == null) {
                if (wallpaper.mode != WallpaperMode.Off && wallpaper.url.isNullOrBlank()) {
                    wallpaperStore.next()
                }
            }

            // 自动更换。只在应用活着的时候走（与博客的做法一致：网页关掉计时器也就没了），
            // 不留后台定时任务 —— 为了一张背景图常驻后台不值当
            // 「跟随手机壁纸」：WallpaperManager 没有"壁纸已更换"的回调，只能在回到前台时重新读一次。
            // 不这样做的话，用户在系统里换了壁纸、回到应用还是旧图 —— 这是这个功能的已知限制里唯一能补偿的一条。
            val wallScope = rememberCoroutineScope()
            val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner, wallpaper.mode) {
                val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                    if (event != androidx.lifecycle.Lifecycle.Event.ON_RESUME) return@LifecycleEventObserver

                    // 「跟随手机壁纸」：WallpaperManager 没有“壁纸已更换”的回调，只能在回到前台时重读。
                    // 这一段**只对跟随手机壁纸有意义**，但下面两件事与壁纸无关，必须在外面。
                    if (wallpaper.mode == WallpaperMode.SystemWallpaper) {
                        wallScope.launch { wallpaperStore.next(force = true) }
                    }

                    // 自动同步（2.2.2）：回到前台时若开启了同步且距上次超过 10 分钟，静默跑一次。
                    // 之前这段被误放在壁纸条件里，导致只有“跟随手机壁纸”时才自动同步（bug）。
                    wallScope.launch { com.jmnext.data.sync.AutoSyncRunner.maybeRun(app) }

                    // 启动检查更新：每天最多一次，只有真有新版本才提示，任何异常都吞掉。
                    // **延迟 5 秒**：让它落在首帧之后，不与冷启动抢 CPU 与网络（实测同进程内会明显拖慢 TotalTime）。
                    wallScope.launch {
                        kotlinx.coroutines.delay(5_000)
                        runCatching { com.jmnext.data.StartupUpdateCheck.run(app) }
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            LaunchedEffect(wallpaper.mode, wallpaper.intervalSeconds) {
                val seconds = wallpaper.intervalSeconds
                if (seconds > 0 && wallpaper.mode != WallpaperMode.Off) {
                    while (true) {
                        delay(seconds * 1_000L)
                        wallpaperStore.next()
                    }
                }
            }

            CompositionLocalProvider(
                LocalRepository provides repository,
                LocalTagBlocker provides app.tagBlocker,
                LocalTagDisplay provides { raw: String -> tagNames.display(raw) },
                com.jmnext.ui.LocalComicActions provides comicActions,
                LocalWallpaperStore provides wallpaperStore,
                // lite：不显示壁纸（用户要求去掉所有壁纸与模糊）。
                // 壁纸一关，依赖它的磨砂/颗粒也自然全部消失 —— 它们的物理前提就是"背后有东西"。
                LocalWallpaper provides if (LiteFeatures.ENABLED) WallpaperState() else wallpaper,
            ) {
                JmTheme(
                    darkTheme = isDark,
                    dynamicColor = dynamicColor,
                    style = themeStyle,
                    options = uiOptions,
                ) {
                    if (showDevWarn) {
                        DevVerificationWarningDialog(
                            onDismiss = {
                                DevVerificationWarning.markShown(this@MainActivity, BuildConfig.VERSION_CODE)
                                showDevWarn = false
                            },
                        )
                    }

                    AmbientBackdrop {
                        JmNavHost(
                            // 基准包专用：adb/root 可以直接落到某个路由，虚拟屏没有输入焦点时靠它翻页
                            debugStartRoute = if (com.jmnext.BuildConfig.APPLICATION_ID.endsWith(".benchmark")) {
                                intent?.getStringExtra("jm_start")?.takeIf { it.isNotBlank() }
                            } else {
                                null
                            },
                            debugStartDelayMs = if (com.jmnext.BuildConfig.APPLICATION_ID.endsWith(".benchmark")) {
                                intent?.getIntExtra("jm_delay", 6000)?.toLong() ?: 6_000L
                            } else {
                                6_000L
                            },
                            readerMode = readerMode,
                            onReaderModeChange = {
                                readerMode = it
                                prefs.readerMode = it
                            },
                            themeMode = themeMode,
                            onThemeModeChange = {
                                themeMode = it
                                prefs.themeMode = it
                            },
                            dynamicColor = dynamicColor,
                            onDynamicColorChange = {
                                dynamicColor = it
                                prefs.dynamicColor = it
                            },
                            themeStyle = themeStyle,
                            onThemeStyleChange = {
                                themeStyle = it
                                prefs.themeStyle = it
                            },
                            isDark = isDark,
                            uiOptions = uiOptions,
                            onUiOptionsChange = {
                                uiOptions = it
                                prefs.uiOptions = it
                            },
                        )

                        comicActionItem?.let { item ->
                            com.jmnext.ui.ComicActionDialog(
                                item = item,
                                onBlockWork = {
                                    app.repository.blockStore?.addWork(item.id)
                                    comicActionItem = null
                                    com.jmnext.ui.Notices.success(getString(R.string.notice_blocked_work_fmt, item.id))
                                },
                                onBlockAuthor = {
                                    val author = item.author.orEmpty().substringBefore(',').trim()
                                    if (author.isNotEmpty()) app.repository.blockStore?.addWord(author)
                                    comicActionItem = null
                                    com.jmnext.ui.Notices.success(getString(R.string.notice_blocked_author_fmt, author))
                                },
                                onDismiss = { comicActionItem = null },
                            )
                        }
                    }
                }
            }
        }
    }
}
