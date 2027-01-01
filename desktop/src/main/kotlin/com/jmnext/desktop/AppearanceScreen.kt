package com.jmnext.desktop
import com.jmnext.desktop.i18n.I18n
import com.jmnext.data.prefs.ComicRenderMode
import com.jmnext.data.prefs.ReaderMode
import com.jmnext.desktop.i18n.tl
import com.jmnext.wallpaper.WallpaperMode

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import java.io.File

/**
 * 外观设置（桌面端，1.9.x）。
 *
 * 为什么先做这个页：观感（风格/壁纸/玻璃浓度）是主观的，让人点着看比"我改一次、
 * 跑一次、你再反馈"快得多。改动即时生效 —— Appearance 里的字段是 mutableState，
 * 界面会立刻重组。
 *
 * 本地图片壁纸用 AWT 的文件选择框（桌面端可用，且不需要额外依赖）。
 */
@Composable
fun AppearanceScreen(onLocaleChange: (String) -> Unit = {}) {
    var refresh by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        Text(tl("外观"), style = MaterialTheme.typography.titleLarge)
        // 语言
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(tl("界面语言"), style = MaterialTheme.typography.titleMedium)
            Text(
                tl("切换后立即生效，并记住下次启动用的语言。"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val currentLang = com.jmnext.desktop.i18n.LocalLocale.current
            val langOptions = listOf(
                "zh-CN" to "简体中文",
                "zh-rTW" to "繁體中文（台灣）",
                "zh-rHK" to "繁體中文（香港）",
                "en" to "English",
                "ja" to "日本語",
                "ru" to "Русский",
                "ko" to "한국어",
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                langOptions.forEach { (code, label) ->
                    JmPrimaryButton(
                        onClick = { onLocaleChange(code) },
                        enabled = code != currentLang,
                    ) { Text(label, style = MaterialTheme.typography.labelSmall) }
                }
            }
        }


        // 风格
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(tl("界面风格"), style = MaterialTheme.typography.titleMedium)
            Text(
                tl("换的不只是透明度 —— 圆角与壁纸是否模糊一起换。手机上的实时背景模糊在桌面上拿不到，这里用等效近似。"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ExpandableOptionRow(
                title = tl("加载动画"),
                options = LoadingAnim.entries.map { it to tl(it.label) },
                selected = Appearance.loadingAnim,
                onSelect = { Appearance.loadingAnim = it; refresh++ },
            )

            ExpandableOptionRow(
                title = tl("界面风格"),
                options = GlassStyle.entries.map { it to tl(it.label) },
                selected = Appearance.style,
                onSelect = { Appearance.style = it; refresh++ },
            )
            Text(
                I18n.trf(
                    if (Appearance.style.blurWallpaper) {
                        "当前：%1\$s（面板透明度 %2\$d%%、圆角 %3\$ddp、壁纸模糊）"
                    } else {
                        "当前：%1\$s（面板透明度 %2\$d%%、圆角 %3\$ddp、壁纸不模糊）"
                    },
                    tl(Appearance.style.label),
                    (Appearance.style.surfaceAlpha * 100).toInt(),
                    Appearance.style.corner,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        // 可调项：观感很主观，与其我猜，不如给你滑杆
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(I18n.trf("壁纸模糊：%1\$ddp", Appearance.wallpaperBlur), style = MaterialTheme.typography.titleMedium)
            androidx.compose.material3.Slider(
                value = Appearance.wallpaperBlur.toFloat(),
                onValueChange = { Appearance.wallpaperBlur = it.toInt(); refresh++ },
                valueRange = 0f..256f,
                modifier = Modifier.width(420.dp),
            )
            Text(I18n.trf("面板浓度：%1\$d%%（在所选风格基础上再调）", (Appearance.effectiveAlpha * 100).toInt()),
                style = MaterialTheme.typography.titleMedium)
            androidx.compose.material3.Slider(
                value = Appearance.alphaScale,
                onValueChange = { Appearance.alphaScale = it; refresh++ },
                valueRange = 0f..1f,
                modifier = Modifier.width(420.dp),
            )
            Text(I18n.trf("壁纸压暗：%1\$d%%（0..100，到 100 壁纸等于纯黑）", Appearance.dim),
                style = MaterialTheme.typography.titleMedium)
            androidx.compose.material3.Slider(
                value = Appearance.dim.toFloat(),
                onValueChange = { Appearance.dim = it.toInt() },
                valueRange = 0f..100f,
                modifier = Modifier.width(420.dp),
            )
        }

        // 壁纸
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(tl("壁纸"), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                WallpaperPreset.entries.forEach { p ->
                    Column(
                        Modifier
                            .width(96.dp)
                            .clip(RoundedCornerShape(Radius.lg))
                            .clickable {
                                Appearance.preset = p
                                Appearance.wallpaperPath = null
                                // 选预设渐变时把在线壁纸关掉，否则两张图会叠着打架
                                RemoteWallpaper.setMode(WallpaperMode.Off)
                                refresh++
                            }
                            .padding(Spacing.xs),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .clip(RoundedCornerShape(Radius.sm))
                                .background(Brush.linearGradient(if (Appearance.dark) p.dark else p.light)),
                        ) {}
                        Text(
                            (if (Appearance.preset == p && Appearance.wallpaperPath == null) "· " else "") + tl(p.label),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(top = Spacing.xs),
                        )
                    }
                }
            }


            // 在线壁纸（模式/换一张/轮换/自定义地址/署名）：见 WallpaperRemoteSection.kt
            WallpaperRemoteSection(onChanged = { refresh++ })
            // 清除壁纸缓存：电脑端此前没有入口，攒够 CACHE_MAX 后池子会一直轮转同一批地址
            TextButton(onClick = {
                scope.launch {
                    RemoteWallpaper.clearCache()
                    refresh++
                }
            }) { Text(tl("清除壁纸缓存")) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                JmPrimaryButton(onClick = {
                    val chosen = pickImageFile()
                    if (chosen != null) {
                        Appearance.wallpaperPath = chosen
                        refresh++
                        Log.line("外观", "选择本地壁纸：$chosen")
                    }
                }) { Text(tl("选择本地图片…")) }

                if (Appearance.wallpaperPath != null) {
                    Text(
                        File(Appearance.wallpaperPath!!).name,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    TextButton(onClick = { Appearance.wallpaperPath = null; refresh++ }) { Text(tl("清除")) }
                }
            }
            Text(
                tl("本地图片壁纸这条路径**尚未验证**（当前实现借用了网络图片加载器读 file://，很可能不通）。" +
                    "如果选了没反应，就是这里的问题，我会改成用本地解码。"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // 深浅色
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            ExpandableOptionRow(
                title = tl("深浅色"),
                options = listOf(false to tl("浅色"), true to tl("深色")),
                selected = Appearance.dark,
                onSelect = { Appearance.dark = it; refresh++ },
            )
            Text(
                if (Appearance.dark) tl("当前：深色") else tl("当前：浅色"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // 漫画渲染：与 Android 同一套语义（彩色/黑白/墨水屏），系数共用 shared 的 ComicRenderMath。
        // 设置页只写，阅读页读 —— 选完下次进阅读页生效。
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(tl("漫画渲染"), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                ComicRenderMode.entries.forEach { m ->
                    val label = m.label
                    JmPrimaryButton(
                        onClick = { ComicRenderPref.mode = m; refresh++ },
                        modifier = Modifier.height(38.dp),
                    ) {
                        Text(
                            if (ComicRenderPref.mode == m) "· $label" else label,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
            Text(
                tl("只作用于漫画画面，不影响界面配色。墨水屏设备选「墨水屏」：去色并提高对比度。"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // 阅读默认形态（照 Android 的 AppPrefs.readerMode 与「我的」页的 ReadingCard）。
        // 设置页只写，取值在阅读页：两边共用 ReaderModePref 这一个键，
        // 所以这里选完，下次进阅读页就是所选形态。
        // 连载更新提醒（照 Android 的 AppPrefs.serialNotify）：开关默认关，由用户主动打开。
        // 桌面端只能在程序运行时提醒 —— Android 靠 AlarmManager 可在后台唤醒，桌面端没有等价机制；
        // 系统托盘不可用时改为在窗口内提示（见 SerialReminder）。
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(tl("连载更新提醒"), style = MaterialTheme.typography.titleMedium)
            Text(
                tl("你追的连载有更新时提醒（默认关）。桌面端仅在程序运行时有效；系统托盘不能用时改为在窗口内提示。"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                listOf(true to tl("开启"), false to tl("关闭")).forEach { (on, label) ->
                    JmPrimaryButton(
                        onClick = { SerialReminder.enabled = on; refresh++ },
                        modifier = Modifier.height(38.dp),
                    ) {
                        Text(if (SerialReminder.enabled == on) "· $label" else label)
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(tl("阅读形态"), style = MaterialTheme.typography.titleMedium)
            Text(
                tl("进入阅读页时的默认形态：纵向连续滚动（与 Android 的默认值一致）或横向逐页。改完下次进阅读页生效。"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                ReaderMode.entries.forEach { m ->
                    val label = if (m == ReaderMode.Scroll) tl("纵向滚动") else tl("横向翻页")
                    JmPrimaryButton(
                        onClick = { ReaderModePref.mode = m; refresh++ },
                        modifier = Modifier.height(38.dp),
                    ) {
                        Text(
                            if (ReaderModePref.mode == m) "· $label" else label,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
            Text(
                I18n.trf(
                    "当前：%1\$s",
                    I18n.tr(if (ReaderModePref.mode == ReaderMode.Scroll) "纵向滚动" else "横向翻页"),
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** 用 AWT 的文件选择框挑一张图片（桌面端自带，无需额外依赖）。返回绝对路径。 */
private fun pickImageFile(): String? = runCatching {
    val dialog = java.awt.FileDialog(null as java.awt.Frame?, I18n.tr("选择壁纸图片"), java.awt.FileDialog.LOAD)
    dialog.setFilenameFilter { _, name ->
        val n = name.lowercase()
        n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".webp")
    }
    dialog.isVisible = true
    val dir = dialog.directory ?: return null
    val file = dialog.file ?: return null
    File(dir, file).absolutePath
}.getOrNull()
