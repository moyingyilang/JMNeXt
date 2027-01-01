package com.jmnext.ui.screens.home

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.jmnext.R
import com.jmnext.ui.theme.Radius
import com.jmnext.data.Daily
import androidx.compose.ui.Alignment
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.filled.Check
import com.jmnext.icons.filled.CalendarMonth
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import com.jmnext.icons.filled.Casino
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jmnext.data.JmRepository
import com.jmnext.ui.ComicTarget
import com.jmnext.ui.components.GlassLevel
import com.jmnext.ui.components.GlassSurface
import com.jmnext.ui.theme.JmTheme
import com.jmnext.ui.theme.Spacing
import com.jmnext.ui.theme.rememberJmMotion
import kotlinx.coroutines.launch
import com.jmnext.ui.Notices

/**
 * 首页的「随机本子」浮动按钮（1.5.6）。
 *
 * ## 位置与形态照源码
 *
 * 官方 Web 客户端首页右下角有一列浮动圆按钮（`MainTopBtn.tsx`），其中一个是骰子
 * （`CasinoIcon`），点击直接进 `randomItem[0].id` 的详情页。这里沿用同样的位置与图标。
 *
 * ## 单击 / 长按
 *
 * - **单击**：直接随机跳一本 —— 骰子会**转两圈**再跳。这不是装饰：拉取要一点点时间，
 *   转起来才说明"我在办事"，否则按下到跳转之间会有一小段没有任何反馈的空档。
 * - **长按**：去随机列表页（[com.jmnext.ui.screens.random.RandomListScreen]）
 *   挑一批 —— 按用户的要求用**跳转**而不是弹窗。
 *
 * ## 屏蔽
 *
 * 随机来源 `JmRepository.randomRecommend()` **已应用标签屏蔽规则**，被屏蔽的本子抽不到；
 * 一批全被挡掉时列表页会如实说明，不留一片空白。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RandomFab(
    repo: JmRepository,
    bottomInset: Dp,
    onOpenComic: (ComicTarget) -> Unit,
    onOpenRandomList: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = JmTheme.colors
    val scope = rememberCoroutineScope()
    // 骰子转动：单击时转两圈。用 Animatable 而不是 animateFloatAsState，
    // 因为要"每次点击都再转一次"，目标值需要累加而不是收敛到某个固定值。
    // token 在 composable 体里取一次；协程里不能再调 remember*（那不是 composable 上下文）
    val jmMotion = rememberJmMotion()
    val spin = remember { Animatable(0f) }

    Box(modifier.padding(end = Spacing.lg, bottom = bottomInset + Spacing.md)) {
        GlassSurface(
            level = GlassLevel.Raised,
            shape = RoundedCornerShape(percent = 50),
            cornerRadius = Radius.pill,
            modifier = Modifier
                .size(52.dp)
                .combinedClickable(
                    onClick = {
                        scope.launch {
                            // 先转起来再拉取：把等待时间变成反馈
                            launch { spin.animateTo(spin.value + 720f, jmMotion.spin.tween()) }
                            val one = runCatching { repo.bootstrap(); repo.randomRecommend() }
                                .getOrDefault(emptyList()).randomOrNull()
                            if (one != null) {
                                // 封面必须走 repo.coverUrl()：列表里的 image 是相对路径，
                                // 直接当 URL 用会加载不出来（随机页那一版就是这么错的）
                                onOpenComic(
                                    ComicTarget(one.id, repo.coverUrl(one), one.name.orEmpty()),
                                )
                            }
                        }
                    },
                    onLongClick = onOpenRandomList,
                ),
        ) {
            Icon(
                imageVector = Icons.Filled.Casino,
                contentDescription = stringResource(R.string.random_fab_cd),
                tint = c.accent,
                modifier = Modifier
                    .padding(Spacing.md)
                    .rotate(spin.value),
            )
        }
    }
}

/**
 * 首页的**快捷本日签到**按钮（1.5.6）。
 *
 * 位置照源码：官方首页右侧那条浮动按钮列里，日历图标（每日签到）就在骰子的**上面**
 * （`MainTopBtn.tsx` 的 `CalendarTodayIcon`）。区别是它那边是"跳到签到页"，
 * 这里是**点一下直接签**，签完图标变成对钩 —— 用户要的是少点一次。
 *
 * 三个判定都按服务端为准，不靠本地记状态：
 * - 已经签过（服务端日历里今天 `signed`）→ 显示对钩、不发请求；
 * - 没有进行中的活动（`daily_id` 为空）→ 如实说，不当成失败；
 * - 重复打卡由服务端在 `msg` 里说明（见 [com.jmnext.data.Daily.isAlreadyChecked]）。
 *
 * **未登录不显示这个按钮**：签到要账号，而"点了让你去登录"在这里是多余的一步。
 */
@Composable
fun DailyQuickFab(
    repo: JmRepository,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val c = JmTheme.colors
    val scope = rememberCoroutineScope()
    val loggedIn = repo.auth.isLoggedIn
    var signedToday by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    /**
     * 服务端说"已经签过了"的次数。
     *
     * 这只是**兜底**：正常情况下收到一次"已签到"就应该把状态置为已签（见下面的处理），
     * 于是不会再有第二次。真到了这个上限说明状态出了问题，那时宁可禁用按钮，
     * 也不要让用户一遍遍点、一遍遍看到同一句提示。
     */
    var alreadyPrompted by remember { mutableStateOf(0) }
    val disabled = signedToday || alreadyPrompted >= MAX_ALREADY_PROMPTS

    // 进首页时问一次服务端"今天签过没有"：本地不记这个状态，换设备/重装都不会错
    LaunchedEffect(loggedIn) {
        if (!loggedIn) {
            signedToday = false
            return@LaunchedEffect
        }
        val uid = repo.auth.member?.uid
        if (uid.isNullOrBlank()) return@LaunchedEffect
        runCatching { repo.daily(uid) }.getOrNull()?.let { d ->
            signedToday = Daily.isSignedToday(
                d.record,
                java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_MONTH),
            )
        }
    }

    if (!loggedIn) return

    // 紧贴骰子上方：骰子高 52dp，再留 Spacing.sm 的缝。
    // 注意提示文字**不能**放在这个 Box 里 —— 它会把外壳撑高，按钮就被顶上去了
    //（上一版就是这么高的），所以提示单独摆一层。
    Box(modifier.padding(end = Spacing.lg, bottom = bottomInset + Spacing.md + 52.dp + Spacing.sm)) {
        GlassSurface(
            level = GlassLevel.Raised,
            // 反色：这块用带色的玻璃（tinted），图标取正文色而不是强调色，
            // 这样它和旁边那颗强调色的骰子不会糊成一片
            tinted = true,
            shape = RoundedCornerShape(percent = 50),
            cornerRadius = Radius.pill,
            modifier = Modifier.size(52.dp).combinedClickable(
                enabled = !disabled,
                onClick = {
                    scope.launch {
                        val uid = repo.auth.member?.uid.orEmpty()
                        val d = runCatching { repo.daily(uid) }.getOrNull()
                        val id = d?.dailyId
                        val today = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_MONTH)
                        when {
                            id.isNullOrBlank() -> {
                                notice = ctx.getString(R.string.checkin_no_active)
                                Notices.show(ctx.getString(R.string.checkin_no_active))
                            }
                            Daily.isSignedToday(d.record, today) -> {
                                // 服务端说今天签过了 —— 那就把状态置为已签，而不是只弹一句提示
                                signedToday = true
                                alreadyPrompted += 1
                                notice = ctx.getString(R.string.checkin_already)
                                Notices.show(ctx.getString(R.string.checkin_already))
                            }
                            else -> runCatching { repo.dailyCheck(uid, id) }.fold(
                                onSuccess = { res ->
                                    signedToday = true
                                    val ok = res.msg?.takeIf { it.isNotBlank() } ?: ctx.getString(R.string.checkin_ok)
                                    notice = ok
                                    Notices.success(ok)
                                },
                                onFailure = {
                                    if (Daily.isAlreadyChecked(it.message)) {
                                        // 服务端在 msg 里说"已经签过了" → 同样是状态问题，置为已签
                                        signedToday = true
                                        alreadyPrompted += 1
                                    }
                                    val why = it.message?.takeIf { m -> m.isNotBlank() } ?: ctx.getString(R.string.checkin_failed)
                                    notice = why
                                    Notices.error(why)
                                },
                            )
                        }
                    }
                },
            ),
        ) {
            Icon(
                imageVector = if (signedToday) Icons.Filled.Check else Icons.Filled.CalendarMonth,
                contentDescription = if (signedToday) stringResource(R.string.checkin_today_done) else stringResource(R.string.checkin_quick),
                tint = c.text,
                modifier = Modifier.padding(Spacing.md),
            )
        }
    }
    // 提示单独一层：offset 只影响绘制位置，不会把上面那个 Box 撑高。
    // 而且它得**有实体**（玻璃胶囊）而不是一行小字 —— 一行小字在壁纸上根本看不清，
    // 提示等于没给（这是用户直接反馈的）。
    notice?.let {
        GlassSurface(
            level = GlassLevel.Card,
            shape = RoundedCornerShape(Radius.pill),
            cornerRadius = Radius.pill,
            modifier = modifier.padding(
                end = Spacing.lg,
                bottom = bottomInset + Spacing.md + 52.dp + Spacing.sm + 60.dp,
            ),
        ) {
            Text(
                text = it,
                style = MaterialTheme.typography.labelMedium,
                color = c.text,
                modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs),
            )
        }
    }
}

/** 服务端连续说"已经签过了"到这个次数就禁用按钮（兜底，正常情况下不该触发）。 */
private const val MAX_ALREADY_PROMPTS = 5
