package com.jmnext.ui.screens.profile

import androidx.compose.ui.res.stringResource
import com.jmnext.R
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.Image
import com.jmnext.data.prefs.SharedPrefsKeyValueStore
import androidx.compose.material3.SwitchDefaults
import com.jmnext.LiteFeatures
import com.jmnext.icons.automirrored.filled.Logout
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.runtime.produceState
import com.jmnext.data.remote.dto.DailyPayload
import com.jmnext.data.Daily
import com.jmnext.JmApp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material3.Button
import com.jmnext.data.AppIcon
import com.jmnext.data.AppIcons
import com.jmnext.ui.Notices
import com.jmnext.data.prefs.AppPrefs
import com.jmnext.data.prefs.ComicRenderMode
import com.jmnext.data.SerialNotify
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalContext
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.content.pm.PackageManager
import android.Manifest
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import com.jmnext.icons.filled.Block
import com.jmnext.icons.filled.ChevronRight
import com.jmnext.icons.filled.BookmarkAdd
import com.jmnext.icons.filled.BookmarkBorder
import com.jmnext.icons.filled.History
import com.jmnext.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Refresh
import com.jmnext.icons.filled.Logout
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import java.io.File
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.launch
import com.jmnext.ui.LocalBottomBarInset
import com.jmnext.BuildConfig
import com.jmnext.data.BlockRules
import com.jmnext.data.wallpaper.WallpaperMode
import com.jmnext.data.wallpaper.WallpaperPermission
import com.jmnext.data.prefs.ReaderMode
import com.jmnext.data.prefs.ThemeMode
import com.jmnext.data.remote.AdBlocker
import com.jmnext.data.remote.JmSession
import com.jmnext.data.remote.dto.JmSettings
import com.jmnext.data.remote.dto.MemberInfo
import com.jmnext.ui.LocalRepository
import com.jmnext.ui.LocalWallpaper
import com.jmnext.ui.LocalWallpaperStore
import com.jmnext.ui.components.ExpandableOptionRow
import com.jmnext.ui.components.GlassQuality
import com.jmnext.ui.components.CategoryChip
import com.jmnext.ui.components.GlassLevel
import com.jmnext.ui.components.GlassSurface
import com.jmnext.ui.components.GlassTopBar
import com.jmnext.ui.theme.SurfaceCraft
import com.jmnext.ui.theme.jmShape
import com.jmnext.ui.theme.JmTheme
import com.jmnext.ui.theme.LocalJmPalette
import com.jmnext.ui.theme.LocalJmSpec
import com.jmnext.ui.theme.Motion
import com.jmnext.ui.theme.Radius
import com.jmnext.ui.theme.Spacing
import com.jmnext.ui.theme.Styles
import com.jmnext.ui.UiOptions
import com.jmnext.ui.theme.MotionStyle
import com.jmnext.ui.theme.ThemeStyle
import com.jmnext.ui.theme.paletteFor


/**
 * 「我的」页。
 *
 * 账号卡在顶部：未登录时只有一个登录入口，登录后展示会员信息并提供收藏/历史的入口。
 * 登录态来自 [com.jmnext.data.auth.AuthStore] 的可观察状态，
 * 因此服务端拒绝凭证导致的被动登出会立刻反映到这里。
 */
@Composable
fun ProfileScreen(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    dynamicColor: Boolean,
    onDynamicColorChange: (Boolean) -> Unit,
    readerMode: ReaderMode,
    onReaderModeChange: (ReaderMode) -> Unit,
    themeStyle: ThemeStyle,
    onThemeStyleChange: (ThemeStyle) -> Unit,
    isDark: Boolean,
    uiOptions: UiOptions,
    onUiOptionsChange: (UiOptions) -> Unit,
    onLogin: () -> Unit,
    onLogout: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenTracking: () -> Unit,
    onOpenNotifications: () -> Unit,
    /** 打开「关于」整页（1.8.0）。 */
    onOpenAbout: () -> Unit,
    onOpenTags: () -> Unit,
    /** 打开 WebDAV 同步页（2.2.2）。 */
    onOpenWebDav: () -> Unit,
    onOpenBlock: () -> Unit,
    onOpenDownloads: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val repo = LocalRepository.current
    val auth by repo.auth.state.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        GlassTopBar(title = stringResource(R.string.profile_title))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Spacing.lg,
                end = Spacing.lg,
                top = Spacing.lg,
                // 悬浮底栏压在上面，底部要把它的高度留出来
                bottom = Spacing.lg + LocalBottomBarInset.current,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            item {
                AccountCard(
                    loggedIn = auth.loggedIn,
                    member = auth.member,
                    onLogin = onLogin,
                    onLogout = onLogout,
                    onOpenFavorites = onOpenFavorites,
                    onOpenHistory = onOpenHistory,
                    onOpenTracking = onOpenTracking,
                    onOpenNotifications = onOpenNotifications,
                    onOpenTags = onOpenTags,
                )
            }
            item { DailyCard(onLogin = onLogin) }
            item {
                AppearanceCard(
                    themeStyle = themeStyle,
                    onThemeStyleChange = onThemeStyleChange,
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                    dynamicColor = dynamicColor,
                    onDynamicColorChange = onDynamicColorChange,
                    isDark = isDark,
                    uiOptions = uiOptions,
                    onUiOptionsChange = onUiOptionsChange,
                )
            }
            // lite 去掉了全部壁纸与模糊功能，这一整张卡就不该出现
            if (!LiteFeatures.ENABLED) item { WallpaperCard() }
            item { BlockCard(onOpenBlock) }
            item { WebDavCard(onOpen = onOpenWebDav) }
            item { DownloadCard(onOpenDownloads = onOpenDownloads) }
            item { TagHarvestCard() }
            item { ReadingCard(readerMode, onReaderModeChange) }
            item { AboutCard(onOpenAbout = onOpenAbout) }
            item { ServerCard() }
            // 崩溃日志入口：只有 debug / tracer 包会落盘（BuildConfig.DEBUG_LOG），正式包不显示
            if (BuildConfig.DEBUG_LOG) item { CrashLogCard() }
        }
    }
}

@Composable
private fun AccountCard(
    loggedIn: Boolean,
    member: MemberInfo?,
    onLogin: () -> Unit,
    onLogout: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenTracking: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenTags: () -> Unit,
) {
    val c = JmTheme.colors
    SettingCard(title = stringResource(R.string.profile_account)) {
        if (!loggedIn) {
            Text(
                text = stringResource(R.string.profile_not_logged_in),
                style = MaterialTheme.typography.bodyLarge,
                color = c.text,
            )
            Text(
                text = stringResource(R.string.profile_account_desc),
                style = MaterialTheme.typography.labelSmall,
                color = c.textTertiary,
                modifier = Modifier.padding(top = Spacing.xxs),
            )
            TextButton(onClick = onLogin) {
                Text(stringResource(R.string.profile_login_register), color = c.accent)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = member?.displayName ?: stringResource(R.string.profile_logged_in),
                    style = MaterialTheme.typography.titleMedium,
                    color = c.text,
                    modifier = Modifier.weight(1f),
                )
                member?.levelName?.takeIf { it.isNotBlank() }?.let { CategoryChip(it) }
            }

            member?.let { info ->
                // DTO 搬到 :shared 之后，跨模块的公开 val 属性不能再被智能转换，
                // 必须先取到局部变量（编译器会报 SMARTCAST_IMPOSSIBLE）
                val coin = info.coin
                if (coin != null) InfoRow(stringResource(R.string.profile_coin), coin)
                InfoRow(stringResource(R.string.profile_level), info.level.toString())
                // 官方此字段表示免广告会员；本应用本身无广告，这里只作为会员状态展示
                InfoRow(stringResource(R.string.profile_adfree), if (info.adFree) stringResource(R.string.profile_adfree_on) else stringResource(R.string.profile_adfree_off))
            }

            // 四个入口**分成两行两列**，而不是挤在一行里按 weight 平分：
            // 每行平分后每格约 160dp，足够放下图标 + 四个汉字；
            // 一行四个的话在 360dp 宽的屏上每格只剩不到 80dp，「观看历史」会被截断。
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                EntryButton(stringResource(R.string.profile_my_favorites), Icons.Filled.BookmarkBorder, onOpenFavorites)
                EntryButton(stringResource(R.string.profile_history), Icons.Filled.History, onOpenHistory)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = Spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                // 追更与标签收藏都在服务端，且都有上限（追更 500 / 标签 50）
                // 未读通知数：服务端在追更作品更新时生成通知，这里只镜像数量。
                // 未登录时不请求（接口要账号），也就不显示角标。
                val repoForUnread = LocalRepository.current
                val loggedInForUnread = repoForUnread.auth.isLoggedIn
                val unread by produceState(initialValue = 0, loggedInForUnread) {
                    value = if (!loggedInForUnread) {
                        0
                    } else {
                        runCatching { repoForUnread.notificationsUnread().total }.getOrDefault(0)
                    }
                }
                // 未读角标挂在"通知"上（语义属于通知），"我的追更"保持干净：
                // 两个入口都带同一个数字会让人以为是两件不同的事
                EntryButton(stringResource(R.string.profile_notifications), Icons.Filled.Notifications, onOpenNotifications, badge = unread)
                EntryButton(stringResource(R.string.profile_tracking), Icons.Filled.NotificationsNone, onOpenTracking)
                EntryButton(stringResource(R.string.profile_tag_favorites), Icons.Filled.BookmarkAdd, onOpenTags)
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = Spacing.xxs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    tint = c.textTertiary,
                    modifier = Modifier.size(16.dp),
                )
                TextButton(onClick = onLogout) {
                    Text(stringResource(R.string.profile_logout), color = c.textSecondary)
                }
            }
        }
    }
}

// 声明为 RowScope 扩展：这样函数体内的 Modifier.weight 才在作用域内
@Composable
private fun RowScope.EntryButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    /** 未读计数；>0 时在标签右侧显示小胶囊。 */
    badge: Int = 0,
) {
    val c = JmTheme.colors
    GlassSurface(
        modifier = Modifier.weight(1f),
        level = GlassLevel.Card,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = c.accent,
                modifier = Modifier.size(18.dp),
            )
            Text(label, style = MaterialTheme.typography.bodyMedium, color = c.text)
            if (badge > 0) {
                // 与分区标题旁的"更新"计数同一套语言（强调色胶囊），用户不用学第二套标记
                Text(
                    text = if (badge > 99) "99+" else badge.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textOnAccent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(Radius.pill))
                        .background(c.accent)
                        .padding(horizontal = Spacing.xs, vertical = 1.dp),
                )
            }
        }
    }
}

/**
 * 内容屏蔽。
 *
 * 三份名单存在本地，命中即隐藏 —— 屏蔽只作用于本机，不影响账号，也不影响官方客户端。
 * 这里只做汇总与入口，增删都在 [com.jmnext.ui.screens.settings.BlockSettingsScreen]。
 */
@Composable
private fun BlockCard(onOpenBlock: () -> Unit) {
    val c = JmTheme.colors
    val store = LocalRepository.current.blockStore
    val rules by store?.state?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(BlockRules()) }
    val total = rules.words.size + rules.categories.size + rules.tags.size

    val subtitle = if (total == 0) {
        stringResource(R.string.profile_block_empty)
    } else {
        stringResource(
            R.string.profile_block_summary_fmt,
            rules.words.size, rules.categories.size, rules.tags.size, total,
        )
    }
    // 扁平分组里的一行：和开关行同高、同一条分隔线，不再是"分组里再套一张卡"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onOpenBlock)
            .padding(vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
            Icon(
                imageVector = Icons.Filled.Block,
                contentDescription = null,
                tint = c.accent,
                modifier = Modifier.size(20.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.profile_block_title),
                    style = MaterialTheme.typography.bodyLarge,
                    color = c.text,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textTertiary,
                )
            }
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = c.textTertiary,
                modifier = Modifier.size(20.dp),
            )
    }
}

/**
 * 外观。
 *
 * 顺序刻意是「先风格、后深浅」：风格决定的是**这套界面像谁**（圆角尺度、表面工艺、
 * 字重、动效），深浅色只是在它之上的一维。先选颜色的界面，用户会以为自己在挑主题包。
 */
@Composable
private fun AppearanceCard(
    themeStyle: ThemeStyle,
    onThemeStyleChange: (ThemeStyle) -> Unit,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    dynamicColor: Boolean,
    onDynamicColorChange: (Boolean) -> Unit,
    isDark: Boolean,
    uiOptions: UiOptions,
    onUiOptionsChange: (UiOptions) -> Unit,
) {
    val c = JmTheme.colors
    SettingCard(title = stringResource(R.string.profile_appearance)) {
        Text(stringResource(R.string.profile_style), style = MaterialTheme.typography.bodyLarge, color = c.text)
        Text(
            text = stringResource(themeStyle.taglineRes),
            style = MaterialTheme.typography.labelSmall,
            color = c.textTertiary,
            modifier = Modifier.padding(top = Spacing.xxs),
        )

        // 预览卡：**用该风格自己的令牌渲染**，所以预览就是它真实的样子，
        // 不是画一张示意图（图会跟实现走散，这种「示意图撒谎」的问题很难被发现）
        // lite 下只列出真正可用的两种纯色风格：另外三种的规格定义已被 R8 删除，
        // 列出来会让用户选到一个不存在的风格（看起来像"选了没用"）
        val availableStyles = if (LiteFeatures.ENABLED) {
            listOf(ThemeStyle.Miuix, ThemeStyle.Material)
        } else {
            ThemeStyle.entries
        }
        // 风格列表：**整幅行**而不是两列预览卡——设置页已经拉平了，
        // 这里再摆一排"卡片里的卡片"就又回到拼凑感。每行一个迷你场景 + 名称 + 说明 + 选中勾。
        availableStyles.forEach { style ->
            StyleRow(
                style = style,
                selected = style == themeStyle,
                isDark = isDark,
                onClick = { onThemeStyleChange(style) },
            )
        }

        Text(
            text = stringResource(R.string.profile_theme),
            style = MaterialTheme.typography.bodyLarge,
            color = c.text,
            modifier = Modifier.padding(top = Spacing.lg),
        )
        ExpandableOptionRow(
            title = stringResource(R.string.profile_home_layout),
            options = listOf(
                com.jmnext.ui.HomeLayout.Bento to stringResource(R.string.profile_home_layout_bento),
                com.jmnext.ui.HomeLayout.Classic to stringResource(R.string.profile_home_layout_classic),
            ),
            selected = uiOptions.homeLayout,
            onSelect = { onUiOptionsChange(uiOptions.copy(homeLayout = it)) },
        )

        ExpandableOptionRow(
            title = stringResource(R.string.profile_theme),
            options = listOf(
                ThemeMode.System to stringResource(R.string.profile_theme_system),
                ThemeMode.Light to stringResource(R.string.profile_theme_light),
                ThemeMode.Dark to stringResource(R.string.profile_theme_dark),
            ),
            selected = themeMode,
            onSelect = onThemeModeChange,
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = Spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = Spacing.md)) {
                Text(stringResource(R.string.profile_dynamic_color), style = MaterialTheme.typography.bodyLarge, color = c.text)
                Text(
                    text = stringResource(R.string.appearance_dynamic_color_desc),
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textTertiary,
                )
            }
            Switch(checked = dynamicColor, onCheckedChange = onDynamicColorChange)
        }
        // ---- 1.5.3 连载更新提醒：**可选、默认关** ----
        //
        // 开关状态直接读写 prefs（而不是像 uiOptions 那样从上层传下来）：
        // 它只影响这一个后台闹钟，不参与主题/界面组合，多绕三层参数不值得。
        val notifyContext = LocalContext.current
        val notifyPrefs = remember(notifyContext) { AppPrefs(SharedPrefsKeyValueStore(notifyContext, "jm_prefs")) }
        var serialNotify by remember { mutableStateOf(notifyPrefs.serialNotify) }
        val askNotifyPermission = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { granted ->
            // 用户拒绝权限时**不把开关打开**：否则会出现"开关是开的、但从来不响"，
            // 那种状态比干脆给不了这个功能更让人困惑
            serialNotify = granted
            notifyPrefs.serialNotify = granted
            if (granted) SerialNotify.enable(notifyContext) else SerialNotify.disable(notifyContext)
        }

        SettingCard(title = stringResource(R.string.profile_serial_notify)) {
            OptionSwitch(
                title = stringResource(R.string.profile_tracking_desc),
                desc = stringResource(R.string.appearance_serial_desc),
                checked = serialNotify,
                onCheckedChange = { want ->
                    val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(
                            notifyContext,
                            Manifest.permission.POST_NOTIFICATIONS,
                        ) != PackageManager.PERMISSION_GRANTED
                    when {
                        !want -> {
                            serialNotify = false
                            notifyPrefs.serialNotify = false
                            SerialNotify.disable(notifyContext)
                        }
                        needsPermission -> askNotifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else -> {
                            serialNotify = true
                            notifyPrefs.serialNotify = true
                            SerialNotify.enable(notifyContext)
                        }
                    }
                },
            )
        }

        // ---- 2.3.3 加载动画可选 ----
        // 放在可选项前面：它只影响"转圈那一下"的观感，不改变布局，用户很容易判断要不要开。
        // lite 下 UiOptions 被 JmTheme 强制回默认值（见 Theme.kt），摆出来只会是死开关。
        if (!LiteFeatures.ENABLED) ExpandableOptionRow(
            title = stringResource(R.string.appearance_loading_anim),
            options = com.jmnext.ui.components.LoadingAnim.entries.map { it to stringResource(it.labelRes) },
            selected = uiOptions.loadingAnim,
            onSelect = { onUiOptionsChange(uiOptions.copy(loadingAnim = it)) },
            // 不传 summary：组件默认显示"当前选项"（例如「经典（GIF）」）。
            // 之前这里传了说明文案，头行永远显示「关闭」开头的那句，看起来像选项被写死。
        )
        Text(
            text = stringResource(R.string.appearance_loading_anim_desc),
            style = MaterialTheme.typography.labelSmall,
            color = c.textTertiary,
            modifier = Modifier.padding(bottom = Spacing.xs),
        )

        // ---- 2.3.3 桌面图标可选 ----
        // 图标靠 activity-alias 切换（见 AppIcons），选中后启动器可能不立刻刷新，
        // 所以说明文案里必须写清"等一会儿/重启桌面"，否则用户以为没生效。
        if (!LiteFeatures.ENABLED) {
            val iconCtx = LocalContext.current
            val iconPrefs = remember(iconCtx) {
                AppPrefs(SharedPrefsKeyValueStore(iconCtx, "jm_prefs"))
            }
            var appIcon by remember { mutableStateOf(AppIcons.byId(iconPrefs.appIcon)) }
            ExpandableOptionRow(
                title = stringResource(R.string.appearance_app_icon),
                options = AppIcon.entries.map { it to stringResource(it.labelRes) },
                selected = appIcon,
                onSelect = {
                    appIcon = it
                    iconPrefs.appIcon = it.id
                    AppIcons.apply(iconCtx, it.id)
                },
                // 同样不传 summary：长说明把标题挤得很窄，且看不到当前选的是哪套
            )
            Text(
                text = stringResource(R.string.appearance_app_icon_desc),
                style = MaterialTheme.typography.labelSmall,
                color = c.textTertiary,
                modifier = Modifier.padding(bottom = Spacing.xs),
            )
        }

        // ---- 1.4.0 的五个可选项：默认全关，升级不动任何人的界面 ----

        // 玻璃质量（2.2.2）：真实 backdrop blur 每帧采样背后像素，比半透明填充贵，
        // 所以给三档。默认「中」。这一项放在最前面 —— 它决定下面几项观感的“底子”。
        // lite 没有玻璃（材质退化为实心），这一项摆出来只会误导
        if (!LiteFeatures.ENABLED) ExpandableOptionRow(
            title = stringResource(R.string.appearance_glass_quality),
            options = GlassQuality.entries.map { it to stringResource(it.labelRes) },
            selected = uiOptions.glassQuality,
            onSelect = { onUiOptionsChange(uiOptions.copy(glassQuality = it)) },
            summary = stringResource(uiOptions.glassQuality.labelRes) + " · " + stringResource(uiOptions.glassQuality.descRes).substringBefore(" ——"),
        )

        OptionSwitch(
            title = stringResource(R.string.appearance_floating_bar),
            desc = stringResource(R.string.appearance_floating_bar_desc),
            checked = uiOptions.floatingBottomBar,
            onCheckedChange = { onUiOptionsChange(uiOptions.copy(floatingBottomBar = it)) },
        )

        OptionSwitch(
            title = stringResource(R.string.appearance_translucent),
            desc = stringResource(R.string.appearance_translucent_desc),
            checked = uiOptions.ultraTranslucent,
            onCheckedChange = { onUiOptionsChange(uiOptions.copy(ultraTranslucent = it)) },
        )

        OptionSwitch(
            title = stringResource(R.string.appearance_monet_blur),
            desc = stringResource(R.string.appearance_monet_blur_desc),
            checked = uiOptions.monetBlur,
            onCheckedChange = { onUiOptionsChange(uiOptions.copy(monetBlur = it)) },
        )

        // 预测性返回：这一项**只在"系统自己没有这一层"的版本上**有意义（Android 13 / 14）。
        //
        //  · Android 15（API 35）起，系统级预测性返回对 targetSdk ≥ 35 的应用默认开启，
        //    是**系统在窗口层面**推整个应用（本应用 targetSdk = 36），应用关不掉。
        //    那时再叠我们这层跟手淡出就是同一件事做两遍 —— JmNavHost 在 35+ 上不生效。
        //  · Android 12 及更早没有预测性返回手势，这一项没有可跟的手。
        //
        // 这两种情况都**置灰并写清原因**：与其让用户"关掉了还看到返回动作"以为开关坏了，
        // 不如如实说明。开关的**存值**保留不动（换回 Android 13 / 14 的设备仍按原样生效）。
        val predictiveBackUsable =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM
        OptionSwitch(
            title = stringResource(R.string.appearance_predictive_back),
            desc = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM ->
                    stringResource(R.string.appearance_predictive_android15)
                predictiveBackUsable ->
                    // 1.4.3 起跟手阶段只做淡、不做缩放（缩放会把整页内容连同封面一起缩），
                    // 文案也必须跟着改 —— 否则用户会去找那个"缩小"。
                    stringResource(R.string.appearance_predictive_on)
                else -> stringResource(R.string.appearance_predictive_unsupported)
            },
            checked = uiOptions.predictiveBack,
            enabled = predictiveBackUsable,
            onCheckedChange = { onUiOptionsChange(uiOptions.copy(predictiveBack = it)) },
        )

        if (!LiteFeatures.ENABLED) {
        // lite 下动效性格被强制为默认（见 Theme.kt），选择器留着只会让人以为可以调
        Text(
            text = stringResource(R.string.appearance_motion),
            style = MaterialTheme.typography.bodyLarge,
            color = c.text,
            modifier = Modifier.padding(top = Spacing.lg),
        )
        Text(
            text = stringResource(uiOptions.motionStyle.taglineRes),
            style = MaterialTheme.typography.labelSmall,
            color = c.textTertiary,
            modifier = Modifier.padding(top = Spacing.xxs),
        )
        // 动效性格：三个值，改用可展开行（与壁纸来源同一套交互）
        ExpandableOptionRow(
            title = stringResource(R.string.appearance_motion_speed),
            options = MotionStyle.entries.map { it to stringResource(it.labelRes) },
            selected = uiOptions.motionStyle,
            onSelect = { onUiOptionsChange(uiOptions.copy(motionStyle = it)) },
            modifier = Modifier.padding(top = Spacing.sm),
        )
        }
    }
}


/** 一行「标题 + 说明 + 开关」。可选项都走它，省得每加一个开关就抄一遍 Row。 */
@Composable
private fun OptionSwitch(
    title: String,
    desc: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    /** 这一项在当前系统上还有没有意义；false 时置灰且点不动（例如 Android 15+ 的预测性返回）。 */
    enabled: Boolean = true,
) {
    // lite 下这些可选项在主题层被**强制关闭**（见 Theme.kt 的退化），
    // 界面上就不该再摆出开关 —— 点了没有任何效果，比没有这个开关更让人困惑。
    if (LiteFeatures.ENABLED) return

    val c = JmTheme.colors
    // HyperOS/Miuix 的分组行：56dp 行高、行间 1px 分隔线，不再每行自己加 12dp 上边距。
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            // 行间分隔线对所有材质生效：HyperOS 的分组列表就是靠这条线读"行"的
            .drawBehind {
                drawLine(
                    color = c.stroke,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            .padding(vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = Spacing.md)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) c.text else c.textTertiary,
            )
            Text(desc, style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            // **关态必须看得见**（1.8.0 用户反馈）：Material3 默认的关态轨道色在自定义调色板
            // （尤其是 lite 的实心风格）下和卡片底色太接近，用户看不出"这个开关现在是关的"，
            // 只能看到一个小小的滑钮。加一条描边，把"轨道在哪、有多长"画出来。
            colors = SwitchDefaults.colors(
                uncheckedTrackColor = c.surface2,
                uncheckedBorderColor = c.textTertiary,
                uncheckedThumbColor = c.textSecondary,
            ),
        )
    }
}

/**
 * 一行风格选项（2.4.0）。
 *
 * 左侧是**用该风格自己的颜色画的迷你场景**（不是示意图），中间名称与说明，右侧选中勾。
 * 行本身不画卡片背景 —— 设置页已经是扁平分组，这里再套卡片就重复了。
 */
@Composable
private fun StyleRow(
    style: ThemeStyle,
    selected: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
) {
    val palette = paletteFor(style, isDark)
    val spec = Styles.of(style)
    val c = JmTheme.colors

    CompositionLocalProvider(
        LocalJmPalette provides palette,
        LocalJmSpec provides spec,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .clickable(onClick = onClick)
                .padding(vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            // 迷你场景：该风格的底 + 一张表面 + 强调色
            Box(
                modifier = Modifier
                    .width(72.dp)
                    .height(48.dp)
                    .clip(jmShape(Radius.sm))
                    .background(palette.backdrop.first()),
            ) {
                Box(
                    modifier = Modifier
                        .padding(Spacing.xs)
                        .fillMaxWidth()
                        .height(28.dp)
                        .clip(jmShape(Radius.md))
                        .background(
                            palette.surface2.copy(
                                alpha = (palette.surface2.alpha * spec.surface.fillAlphaScale)
                                    .coerceIn(0f, 1f),
                            ),
                        ),
                ) {
                    Box(
                        Modifier
                            .padding(start = Spacing.xs, top = Spacing.xs)
                            .width(18.dp)
                            .height(6.dp)
                            .clip(jmShape(Radius.pill))
                            .background(palette.accent),
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = style.label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (selected) c.accent else c.text,
                )
                Text(
                    text = stringResource(style.taglineRes),
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = c.accent,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/**
 * 一张风格预览卡。
 *
 * 做法是**临时把该风格的配色与参数提供给子树**，再让正常的 [GlassSurface] 去画 ——
 * 于是预览与本尊共用同一套绘制代码。这样以后改 GlassSurface，预览不会偷偷变得不准。
 */
@Composable
private fun StyleOption(
    style: ThemeStyle,
    selected: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = paletteFor(style, isDark)
    val spec = Styles.of(style)
    val c = JmTheme.colors

    CompositionLocalProvider(
        LocalJmPalette provides palette,
        LocalJmSpec provides spec,
    ) {
        GlassSurface(
            modifier = modifier,
            level = GlassLevel.Card,
            shape = jmShape(Radius.lg),
            onClick = onClick,
        ) {
            Column(Modifier.fillMaxWidth().padding(Spacing.sm)) {
                // 迷你场景：这张风格下的「背景 + 一张卡片 + 强调色」
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .clip(jmShape(Radius.sm))
                        .background(palette.backdrop.first()),
                ) {
                    Box(
                        modifier = Modifier
                            .padding(Spacing.xs)
                            .fillMaxWidth()
                            .height(28.dp)
                            .clip(jmShape(Radius.md))
                            .background(
                                palette.surface2.copy(
                                    alpha = (palette.surface2.alpha * spec.surface.fillAlphaScale)
                                        .coerceIn(0f, 1f),
                                ),
                            ),
                    )
                    Box(
                        modifier = Modifier
                            .padding(start = Spacing.sm + Spacing.xs, top = Spacing.md)
                            .size(12.dp)
                            .clip(RoundedCornerShape(Radius.pill))
                            .background(palette.accent),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = style.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) palette.accent else c.text,
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) {
                        Text(stringResource(R.string.profile_current), style = MaterialTheme.typography.labelSmall, color = palette.accent)
                    }
                }
            }
        }
    }
}

/**
 * 壁纸。
 *
 * 默认档是「纯渐变」：**不发任何请求**。这一点与博客相反（博客默认 Bing），
 * 因为这里是阅读器 —— 想要背景图的人自己开，开的时候也告诉他这会连出去。
 *
 * 四个来源沿用了博客 `src/config/wallpapers.ts` 的接口地址；博客还有「二次元自选」
 * 那种按图源勾选的模式，需要把几百条图集合打包进来，这里没做，换成了一个自定义地址。
 * 缓慢缩放（Ken Burns）也没做：阅读时背景一直在动，是干扰而不是装饰。
 */
@Composable
private fun WallpaperCard() {
    val c = JmTheme.colors
    val store = LocalWallpaperStore.current
    val wall = LocalWallpaper.current
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    // 权限被拒时也要能回到「跟随手机壁纸」这个选项，所以把待处理的模式记下来，授权回调里再落实
    val pendingMode = remember { androidx.compose.runtime.mutableStateOf<WallpaperMode?>(null) }
    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { grantedFlag ->
        val m = pendingMode.value
        pendingMode.value = null
        if (m != null && grantedFlag) {
            store?.setMode(m)
            scope.launch { store?.next(force = true) }
        }
    }

    SettingCard(title = stringResource(R.string.appearance_wallpaper)) {
        // 来源有七八个选项，平铺成 chips 会挤成两三行；改成可展开的竖向列表（参照 bvds 的两段式展开）。
        com.jmnext.ui.components.ExpandableOptionRow(
            title = stringResource(R.string.appearance_wallpaper_source),
            options = WallpaperMode.entries.map { it to stringResource(it.labelRes) },
            selected = wall.mode,
            onSelect = { mode ->
                // 选「跟随手机壁纸」时先要权限：没有权限时 getDrawable 是**静默返回 null** 的，
                // 等失败了再查日志根本看不出是权限问题（踩过）。
                val perm = WallpaperPermission.required()
                val needPerm = mode == WallpaperMode.SystemWallpaper &&
                    perm != null && !WallpaperPermission.granted(context)
                if (needPerm) {
                    pendingMode.value = mode
                    permissionLauncher.launch(perm!!)
                } else {
                    store?.setMode(mode)
                    if (mode != WallpaperMode.Off) scope.launch { store?.next(force = true) }
                }
            },
        )

        Text(
            text = stringResource(wall.mode.descRes),
            style = MaterialTheme.typography.labelSmall,
            color = c.textTertiary,
            modifier = Modifier.padding(top = Spacing.sm),
        )

        if (wall.mode == WallpaperMode.Custom) {
            var draft by remember { mutableStateOf(wall.customUrl) }
            OutlinedTextField(
                value = draft,
                onValueChange = {
                    draft = it
                    store?.setCustomUrl(it)
                },
                singleLine = true,
                placeholder = { Text("https://…/image.jpg", color = c.textTertiary) },
                modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
            )
            TextButton(onClick = { scope.launch { store?.next(force = true) } }) {
                Text(stringResource(R.string.profile_apply_url), color = c.accent)
            }
        }

        if (wall.mode != WallpaperMode.Off && wall.mode != WallpaperMode.Custom) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = { scope.launch { store?.next(force = true) } },
                    enabled = wall.loading != true,
                ) {
                    Text(if (wall.loading) stringResource(R.string.appearance_wallpaper_loading) else stringResource(R.string.appearance_wallpaper_change), color = c.accent)
                }
                IconButton(onClick = { scope.launch { store?.next(force = true) } }) {
                    Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.appearance_wallpaper_change), tint = c.accent)
                }
                Text(
                    text = when (val iv = wall.intervalSeconds) {
                        0 -> stringResource(R.string.appearance_wallpaper_auto_off)
                        else -> stringResource(
                            R.string.appearance_wallpaper_auto_every,
                            if (iv < 60) stringResource(R.string.profile_seconds_fmt, iv) else if (iv % 3600 == 0) stringResource(R.string.profile_hours_fmt, iv / 3600) else stringResource(R.string.profile_minutes_fmt, iv / 60),
                        )
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textTertiary,
                    modifier = Modifier.weight(1f),
                )
            }

            // 档位改成秒级：用户要按「时/分/秒」控制粒度（原来最细只有 1 分钟）
            // 自动切换间隔：七个档位，改用可展开行
            ExpandableOptionRow(
                title = stringResource(R.string.appearance_wallpaper_auto),
                options = listOf(
                    0 to stringResource(R.string.appearance_off), 10 to stringResource(R.string.profile_seconds_fmt, 10), 30 to stringResource(R.string.profile_seconds_fmt, 30), 60 to stringResource(R.string.profile_minutes_fmt, 1),
                    300 to stringResource(R.string.profile_minutes_fmt, 5), 1800 to stringResource(R.string.profile_minutes_fmt, 30), 3600 to stringResource(R.string.profile_hours_fmt, 1),
                ),
                selected = wall.intervalSeconds,
                onSelect = { store?.setIntervalSeconds(it) },
            )
            // 清缓存：此前没有入口（用户反馈"翻来覆去只有那几张、也清不掉"）
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { scope.launch { store?.clearCache() } }) {
                    Text(stringResource(R.string.appearance_wallpaper_clear_cache), color = c.accent)
                }
                Text(
                    text = stringResource(R.string.appearance_wallpaper_clear_cache_desc),
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textTertiary,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (wall.mode != WallpaperMode.Off) {
            Text(
                text = stringResource(R.string.appearance_wallpaper_blur_fmt, wall.blur),
                style = MaterialTheme.typography.labelSmall,
                color = c.textSecondary,
                modifier = Modifier.padding(top = Spacing.md),
            )
            Slider(
                value = wall.blur.toFloat(),
                onValueChange = { store?.setBlur(it.toInt()) },
                valueRange = 0f..24f,
                steps = 23,
            )
            Text(
                text = stringResource(R.string.appearance_wallpaper_dim_fmt, "%.2f".format(wall.dim)),
                style = MaterialTheme.typography.labelSmall,
                color = c.textSecondary,
            )
            Slider(
                value = wall.dim,
                onValueChange = { store?.setDim(it) },
                valueRange = 0f..0.6f,
            )
        }

        wall.credit?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = stringResource(R.string.profile_image_fmt, it),
                style = MaterialTheme.typography.labelSmall,
                color = c.textTertiary,
                modifier = Modifier.padding(top = Spacing.sm),
            )
        }
        wall.error?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.labelSmall,
                color = c.error,
                modifier = Modifier.padding(top = Spacing.sm),
            )
        }
    }
}

/**
 * 阅读设置。
 *
 * 阅读页顶栏也能切换形态，而且**两边是同一份状态**：在阅读页里切了，这张卡片立刻跟着变，
 * 那次切换也会成为下次打开的默认值。这一条与官方的「只在本次会话内切换」不同，
 * 是刻意的取舍 —— 手机阅读时用户往往长期偏好某一种形态，切一次就该一直记住。
 *
 * 文案必须与行为一致：这里原先写的是「阅读页顶栏改的是当下、这里决定默认」，
 * 而阅读页的切换其实会写回默认值，读起来像两个互不相干的设置。
 */
@Composable
private fun ReadingCard(
    readerMode: ReaderMode,
    onReaderModeChange: (ReaderMode) -> Unit,
) {
    val c = JmTheme.colors
    // 漫画渲染模式：直接在此读写偏好（避免把参数一路从 NavHost/Activity 传进来）
    val renderCtx = androidx.compose.ui.platform.LocalContext.current
    val renderPrefs = remember(renderCtx) {
        AppPrefs(SharedPrefsKeyValueStore(renderCtx, "jm_prefs"))
    }
    var comicRenderMode by remember { mutableStateOf(renderPrefs.comicRenderMode) }
    SettingCard(title = stringResource(R.string.profile_reading)) {
        Text(stringResource(R.string.profile_default_reader), style = MaterialTheme.typography.bodyLarge, color = c.text)
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
        ) {
            ReaderMode.entries.forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = readerMode == mode,
                    onClick = { onReaderModeChange(mode) },
                    shape = SegmentedButtonDefaults.itemShape(index, ReaderMode.entries.size),
                ) {
                    Text(
                        text = when (mode) {
                            ReaderMode.Scroll -> stringResource(R.string.reader_mode_scroll)
                            ReaderMode.Page -> stringResource(R.string.reader_mode_page)
                        },
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.reader_mode_note),
            style = MaterialTheme.typography.labelSmall,
            color = c.textTertiary,
            modifier = Modifier.padding(top = Spacing.sm),
        )
        Text(
            text = stringResource(R.string.comic_render),
            style = MaterialTheme.typography.bodyLarge,
            color = c.text,
            modifier = Modifier.padding(top = Spacing.md),
        )
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
        ) {
            ComicRenderMode.entries.forEachIndexed { index, m ->
                SegmentedButton(
                    selected = comicRenderMode == m,
                    onClick = {
                        comicRenderMode = m
                        renderPrefs.comicRenderMode = m   // 下次进阅读器生效
                    },
                    shape = SegmentedButtonDefaults.itemShape(index, ComicRenderMode.entries.size),
                ) {
                    Text(stringResource(renderLabel(m)), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Text(
            text = stringResource(R.string.render_note_fmt, stringResource(renderHint(comicRenderMode))),
            style = MaterialTheme.typography.labelSmall,
            color = c.textTertiary,
            modifier = Modifier.padding(top = Spacing.sm),
        )
    }
}

@Composable

private fun AboutCard(onOpenAbout: () -> Unit) {
    val c = JmTheme.colors
    // 关于入口，只有标题、版本和箭头
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        level = GlassLevel.Card,
        onClick = onOpenAbout,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = Spacing.lg, vertical = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.about_entry),
                    style = MaterialTheme.typography.bodyLarge,
                    color = c.text,
                )
                Text(
                    // 实际版本：debug 包会带 .debug 后缀（BuildConfig.VERSION_NAME 原样取）
                    text = stringResource(R.string.about_version_fmt, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textTertiary,
                    modifier = Modifier.padding(top = Spacing.xxs),
                )
            }
            Text("›", style = MaterialTheme.typography.bodyLarge, color = c.textTertiary)
        }
    }
}

/**
 * 服务端信息与协议对齐状态。
 *
 * 这里刻意**不做成「检查更新」**：服务端回的 `jm3_version` 是官方 App 的版本，
 * 与本应用的版本没有可比性，拿它提示「有新版本」是误导。
 *
 * 真正有用的是它作为**协议对齐探针**：本应用在 `Tokenparam` 里上报的版本是照官方版本填的
 * （见 `JmSession.DEFAULT_CLIENT_VERSION`），一旦这里与服务端不一致，
 * 说明服务端已在面向新的客户端行为，当前实现可能需要跟进。
 */
@Composable
private fun ServerCard() {
    val repo = LocalRepository.current
    val c = JmTheme.colors
    var settings by remember { mutableStateOf<JmSettings?>(null) }
    var checked by remember { mutableStateOf(false) }
    /**
     * 读取失败的原因。
     *
     * 与「读到了、但服务端没给这个字段」必须分开显示：前者是网络问题（重试可能就好），
     * 后者是一条协议事实（服务端确实不下发）。两者都写成「未提供」，用户会以为
     * 服务端没这个字段，于是根本不会想到去重试。
     */
    var failure by remember { mutableStateOf<String?>(null) }
    // 用递增的 key 驱动重读：LaunchedEffect(Unit) 只会跑一次，
    // 若只把状态清空而不换 key，按钮点了不会有任何反应
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(reloadKey) {
        checked = false
        failure = null
        val result = runCatching {
            repo.bootstrap()
            repo.settings()
        }
        settings = result.getOrNull()
        failure = result.exceptionOrNull()?.message
        checked = true
    }

    val serverVersion = settings?.jm3Version?.takeIf { it.isNotBlank() }
    val clientVersion = JmSession.DEFAULT_CLIENT_VERSION
    val aligned = serverVersion == null || serverVersion == clientVersion

    SettingCard(title = stringResource(R.string.server_title)) {
        InfoRow(
            stringResource(R.string.server_official),
            serverVersion ?: when {
                !checked -> stringResource(R.string.server_loading)
                failure != null -> stringResource(R.string.server_read_failed)
                else -> stringResource(R.string.server_not_provided)
            },
        )

        if (failure != null) {
            Text(
                text = failure.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = c.error,
                modifier = Modifier.padding(top = Spacing.xs),
            )
        }
        InfoRow(stringResource(R.string.server_client_version), clientVersion)
        InfoRow(stringResource(R.string.server_alignment), if (aligned) stringResource(R.string.server_aligned) else stringResource(R.string.server_may_changed))

        if (!aligned) {
            Text(
                text = stringResource(R.string.profile_server_drift_fmt, serverVersion, clientVersion),
                color = c.error,
                modifier = Modifier.padding(top = Spacing.xs),
            )
        }

        settings?.jm3VersionInfo?.takeIf { it.isNotBlank() }?.let { info ->
            Text(
                text = info,
                style = MaterialTheme.typography.labelSmall,
                color = c.textSecondary,
                modifier = Modifier.padding(top = Spacing.sm),
            )
        }

        TextButton(onClick = { reloadKey++ }) {
            Text(stringResource(R.string.server_reread), color = c.accent)
        }
    }
}

@Composable
private fun SettingCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    // 2.4.0：设置项改成**扁平分组**（无卡片、只有标题 + 分隔线行），
    // 这是 HyperOS/Miuix 系统设置的排法；卡片留给"内容分组"（详情简介、关于信息块）。
    com.jmnext.ui.components.JmSettingsSection(title = title, content = content)
}

@Composable
private fun InfoRow(label: String, value: String) {
    // 统一到 JmInfoRow：分隔线与排版只有一处实现（2.3.4.x）
    com.jmnext.ui.components.JmInfoRow(label, value)
}

/** 从 `2026-10-01` 这类日期串里取出"几号"（1..31）；取不出来返回 null。 */
private fun dayOfMonth(date: String?): Int? = date
    ?.trim()
    ?.takeLast(2)
    ?.trimStart('0')
    ?.takeIf { it.isNotEmpty() }
    ?.toIntOrNull()

/**
 * 每日签到（1.5.4）。
 *
 * 放在**账号卡正下方**：它需要登录、读到的是这个账号的签到状态，和上面的账号信息是一件事。
 * 之前它被错插在「外观」卡内部，所以位置不对。
 *
 * 未登录时**不显示签到界面**（日历与进度都没有意义），只留一句「登录后再签到」并可点击去登录。
 */
@Composable
private fun DailyCard(onLogin: () -> Unit) {
    val c = JmTheme.colors
    // ---- 1.5.4 每日签到 ----
    //
    // 签到需要登录（接口要 user_id），未登录时不发起任何请求，只给一句说明。
    // 活动数据按 uid 拉取：换账号必须重新拉，否则会把上一个账号的签到状态显示出来。
    val dailyContext = LocalContext.current
    val auth = remember(dailyContext) {
        (dailyContext.applicationContext as JmApp).authStore
    }
    val authState by auth.state.collectAsStateWithLifecycle()
    val uid = authState.member?.uid
    val repo = LocalRepository.current
    val scope = rememberCoroutineScope()
    var daily by remember { mutableStateOf<DailyPayload?>(null) }
    var dailyLoading by remember { mutableStateOf(false) }
    var dailyNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(uid) {
        daily = null
        dailyNotice = null
        if (uid.isNullOrBlank()) return@LaunchedEffect
        dailyLoading = true
        daily = runCatching { repo.daily(uid) }.getOrNull()
        dailyLoading = false
    }

    SettingCard(title = stringResource(R.string.daily_title)) {
        when {
            uid.isNullOrBlank() -> Text(
                // 未登录不摆出签到界面（日历与进度都没有意义），只留一个能点的入口：
                // 说明这个功能存在，以及怎么用上它
                text = stringResource(R.string.daily_login_first),
                style = MaterialTheme.typography.bodyMedium,
                color = c.accent,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onLogin)
                    .padding(vertical = Spacing.xs),
            )

            dailyLoading -> Text(
                text = stringResource(R.string.daily_loading),
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
            )

            daily == null -> Text(
                // 说明两种可能，而不是直接说"失败"：没有进行中的活动也会走到这里
                text = stringResource(R.string.daily_none),
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
            )

            else -> {
                val d = daily!!
                val complete = Daily.isComplete(d.record)
                // 今天签没签以服务端为准（日历里今天那格 signed）—— 用户点完签到，
                // 这里必须立刻显示「今天已签到」，而不是还摆着一个可点的按钮
                val signedToday = Daily.isSignedToday(
                    d.record,
                    java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_MONTH),
                )
                Text(
                    text = d.eventName ?: stringResource(R.string.profile_event_fallback),
                    style = MaterialTheme.typography.bodyLarge,
                    color = c.text,
                    modifier = Modifier.padding(top = Spacing.sm),
                )
                Text(
                    text = stringResource(R.string.profile_signed_fmt, Daily.signedCount(d.record), Daily.totalDays(d.record)),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
                // 按周铺格子：外层是周、内层是这一周的七天，与服务端返回的结构一致
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    d.record.forEach { week ->
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            week.forEach { day ->
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(Radius.sm))
                                        .background(if (day.signed) c.accent else c.surface2)
                                        .semantics {
                                            // 无障碍读到的应是"几号、签没签"，而不是一个空方块
                                            contentDescription = buildString {
                                                dayOfMonth(day.date)?.let { append(dailyContext.getString(R.string.profile_day_fmt, it)) }
                                                append(if (day.signed) dailyContext.getString(R.string.profile_signed_tag) else dailyContext.getString(R.string.profile_unsigned_tag))
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    // 只靠颜色用户看不出哪格是哪天，所以写上"几号"
                                    dayOfMonth(day.date)?.let { n ->
                                        Text(
                                            text = n.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (day.signed) c.textOnAccent else c.textSecondary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    modifier = Modifier.padding(top = Spacing.sm),
                ) {
                    Button(
                        // 已经签完就禁用；没有 daily_id 时也禁用（服务端没给可打卡的活动）
                        enabled = !complete && !signedToday && !d.dailyId.isNullOrBlank(),
                        onClick = {
                            val id = d.dailyId ?: return@Button
                            scope.launch {
                                dailyNotice = runCatching { repo.dailyCheck(uid, id) }
                                    .fold(
                                        onSuccess = { res ->
                                            if (Daily.isAlreadyChecked(res.msg)) {
                                                dailyContext.getString(R.string.daily_today_signed)
                                            } else {
                                                // 打完卡立刻重拉，让格子上的状态与按钮跟着变
                                                daily = runCatching { repo.daily(uid) }.getOrNull()
                                                res.msg?.takeIf { it.isNotBlank() } ?: dailyContext.getString(R.string.checkin_ok)
                                            }
                                        },
                                        onFailure = { dailyContext.getString(R.string.checkin_failed) },
                                    )
                            }
                        },
                    ) {
                        Text(
                            when {
                                signedToday -> stringResource(R.string.daily_today_signed)
                                complete -> stringResource(R.string.daily_complete)
                                else -> stringResource(R.string.daily_sign)
                            },
                        )
                    }

                    DailyHistorySection(repo = repo, uid = uid)

                    dailyNotice?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                        )
                    }
                }
            }
        }
    }
}

/**
 * WebDAV 同步入口（2.2.2）。
 *
 * 只做汇总与入口，真正的表单在 [com.jmnext.ui.screens.settings.WebDavScreen]。
 * 这里显示是否开启、远端路径，避免用户忘记自己配过什么。
 */
@Composable
private fun WebDavCard(onOpen: () -> Unit) {
    val c = JmTheme.colors
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as com.jmnext.JmApp
    val cfg = remember { app.syncSettings.load() }

    SettingCard(title = stringResource(R.string.webdav_title)) {
        InfoRow(stringResource(R.string.webdav_status), if (cfg.enabled) stringResource(R.string.webdav_on) else stringResource(R.string.webdav_off))
        InfoRow(stringResource(R.string.webdav_path), cfg.path.ifBlank { "—" })
        Text(
            text = if (cfg.isUsable) {
                stringResource(R.string.profile_webdav_desc)
            } else {
                stringResource(R.string.profile_webdav_empty)
            },
            style = MaterialTheme.typography.labelSmall,
            color = c.textTertiary,
            modifier = Modifier.padding(top = Spacing.sm),
        )
        TextButton(onClick = onOpen, modifier = Modifier.padding(top = Spacing.xs)) {
            Text(if (cfg.isUsable) stringResource(R.string.webdav_sync) else stringResource(R.string.webdav_configure), color = c.accent)
        }
    }
}

/**
 * 崩溃日志（仅 debug / tracer 包显示）。
 *
 * 日志由 [com.jmnext.data.CrashLogger] 写在 `filesDir/logs/crash-*.txt`。
 * 这里不弹系统分享面板（要配 FileProvider），而是**复制到剪贴板** + 可删除，
 * 够用且不引入额外配置。
 */
@Composable
private fun CrashLogCard() {
    val c = JmTheme.colors
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var last by remember { mutableStateOf<File?>(null) }
    var info by remember { mutableStateOf("") }
    var reload by remember { mutableStateOf(0) }

    LaunchedEffect(reload) {
        val f = com.jmnext.data.CrashLogger.lastCrash(ctx)
        last = f
        info = if (f == null) {
            ctx.getString(R.string.crash_none)
        } else {
            val text = runCatching { f.readText() }.getOrDefault("")
            val firstLine = text.lineSequence().firstOrNull { it.startsWith("time:") } ?: ""
            "${f.name}　${firstLine.removePrefix("time:").trim()}"
        }
    }

    SettingCard(title = stringResource(R.string.crash_title)) {
        InfoRow(stringResource(R.string.profile_logs_status), info)
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            TextButton(
                enabled = last != null,
                onClick = {
                    val text = last?.let { runCatching { it.readText() }.getOrNull() }.orEmpty()
                    val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                        as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("jmnext-crash", text))
                    com.jmnext.ui.Notices.show(ctx.getString(R.string.profile_crash_copied))
                },
            ) { Text(stringResource(R.string.profile_crash_copy)) }

            TextButton(
                enabled = last != null,
                onClick = {
                    last?.delete()
                    reload++
                    com.jmnext.ui.Notices.show(ctx.getString(R.string.profile_crash_deleted))
                },
            ) { Text(stringResource(R.string.profile_crash_delete), color = c.error) }
        }
        Text(
            text = stringResource(R.string.profile_crash_path),
            style = MaterialTheme.typography.labelSmall,
            color = c.textTertiary,
            modifier = Modifier.padding(top = Spacing.xs),
        )
    }
}

/** 漫画渲染模式的显示名：shared 模块没有 Android 资源，映射放在界面层。 */
@androidx.annotation.StringRes
private fun renderLabel(mode: ComicRenderMode): Int = when (mode) {
    ComicRenderMode.Color -> R.string.render_color
    ComicRenderMode.Grayscale -> R.string.render_gray
    ComicRenderMode.Ink -> R.string.render_ink
}

/** 同一档位的说明。 */
@androidx.annotation.StringRes
private fun renderHint(mode: ComicRenderMode): Int = when (mode) {
    ComicRenderMode.Color -> R.string.render_color_hint
    ComicRenderMode.Grayscale -> R.string.render_gray_hint
    ComicRenderMode.Ink -> R.string.render_ink_hint
}

/**
 * 下载（2.4.0）：下载器二选一（系统 / 内置）+ 进入下载管理。
 */
@Composable
private fun DownloadCard(onOpenDownloads: () -> Unit) {
    val c = JmTheme.colors
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember(context) { AppPrefs(SharedPrefsKeyValueStore(context, "jm_prefs")) }
    var engine by remember { mutableStateOf(prefs.downloadEngine) }
    SettingCard(title = "下载") {
        ExpandableOptionRow(
            title = "下载器",
            options = listOf(
                "system" to "系统下载器（后台、通知）",
                "builtin" to "内置下载器（应用内进度）",
            ),
            selected = engine,
            onSelect = {
                engine = it
                prefs.downloadEngine = it
            },
        )
    }
}


/**
 * 标签采集（2.5.0）。
 *
 * 默认关闭；开启后只记录用户真实浏览时已经拿到的标签，导出由用户主动触发。
 * 见 docs/TAG-HARVEST.md。
 */
@Composable
private fun TagHarvestCard() {
    val c = JmTheme.colors
    val context = androidx.compose.ui.platform.LocalContext.current
    val app = context.applicationContext as com.jmnext.JmApp
    val harvest = app.tagHarvest
    val prefs = remember(context) { app.appPrefs }
    var enabled by remember { mutableStateOf(prefs.tagHarvest) }
    var mode by remember { mutableStateOf(prefs.tagUploadMode) }
    var count by remember { mutableStateOf(harvest.count()) }
    var tagCount by remember { mutableStateOf(harvest.tagCount()) }
    var busy by remember { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    fun refresh() {
        count = harvest.count()
        tagCount = harvest.tagCount()
    }

    SettingCard(title = "标签库") {
        ExpandableOptionRow(
            title = "帮助完善标签库",
            options = listOf(
                "off" to "关闭（不采集）",
                "on" to "开启：只记录浏览到的标签与作品 id",
            ),
            selected = if (enabled) "on" else "off",
            onSelect = {
                enabled = it == "on"
                prefs.tagHarvest = enabled
                harvest.enabled = enabled
                Notices.success(if (enabled) "已开启标签采集" else "已关闭标签采集")
            },
        )
        ExpandableOptionRow(
            title = "上传方式",
            options = listOf(
                "manual" to "手动：只在点「上传」时提交",
                "immediate" to "立即：采集后尽快提交（30 分钟最多一次）",
                "daily" to "每天 00:00 自动提交",
            ),
            selected = mode,
            onSelect = {
                mode = it
                prefs.tagUploadMode = it
                com.jmnext.data.tags.TagUploadScheduler.syncDaily(context)
                com.jmnext.data.tags.TagUploadScheduler.maybeImmediate(context)
            },
        )
        Text(
            text = "只上传：作品 id、标签原文、随机去重码。" +
                "不上传账号、机型、位置、其他应用数据。",
            style = MaterialTheme.typography.labelSmall,
            color = c.textTertiary,
            modifier = Modifier.padding(vertical = Spacing.xs),
        )
        Text(
            text = "已采集 $count 部作品 · $tagCount 个标签",
            style = MaterialTheme.typography.labelSmall,
            color = c.textTertiary,
            modifier = Modifier.padding(vertical = Spacing.xs),
        )

        // 译名词库：数据来自 GitHub Release，只影响界面显示，不改变搜索与屏蔽用的原始标签
        val libInfo by app.tagLibrary.info.collectAsStateWithLifecycle()
        val libBusy by app.tagLibrary.busy.collectAsStateWithLifecycle()
        Text(
            text = if (libInfo == null || (libInfo?.tags ?: 0) == 0) {
                "译名词库：尚未下载（界面先显示原文）"
            } else {
                val at = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                    .format(java.util.Date(libInfo!!.checkedAt.takeIf { it > 0 } ?: System.currentTimeMillis()))
                "译名词库：${libInfo!!.tags} 个标签 · 检查于 $at"
            },
            style = MaterialTheme.typography.labelSmall,
            color = c.textTertiary,
            modifier = Modifier.padding(vertical = Spacing.xs),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            TextButton(
                enabled = !libBusy,
                onClick = {
                    scope.launch {
                        val r = app.tagLibrary.refreshNow()
                        Notices.success(
                            when {
                                r.isFailure -> "更新失败：${r.exceptionOrNull()?.message ?: "网络错误"}"
                                r.getOrDefault(false) -> "词库已更新"
                                else -> "已是最新词库"
                            }
                        )
                    }
                },
            ) { Text(if (libBusy) "更新中…" else "立即更新词库") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            TextButton(
                enabled = !busy && count > 0,
                onClick = {
                    busy = true
                    scope.launch {
                        val pack = harvest.exportGzip()
                        busy = false
                        if (pack == null) {
                            Notices.success("还没有采集到数据")
                        } else {
                            runCatching {
                                val uri = androidx.core.content.FileProvider.getUriForFile(
                                    context, "${context.packageName}.files", pack.file,
                                )
                                context.startActivity(
                                    android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                        type = "application/gzip"
                                        putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    },
                                )
                            }.onFailure { Notices.success("分享失败：${it.message}") }
                        }
                    }
                },
            ) { Text("导出并分享") }
            TextButton(
                enabled = !busy && count > 0,
                onClick = {
                    busy = true
                    scope.launch {
                        val r = harvest.upload(prefs.tagUploadUrl, prefs.tagDeviceCode)
                        busy = false
                        r.onSuccess { n ->
                            Notices.success("已提交 $n 条，感谢")
                            refresh()
                        }.onFailure {
                            Notices.success("上传失败：${it.message}")
                        }
                    }
                },
            ) { Text("上传") }
            TextButton(
                enabled = !busy && count > 0,
                onClick = {
                    harvest.clear()
                    refresh()
                    Notices.success("已清除本地采集数据")
                },
            ) { Text("清除本地") }
        }
    }
}
