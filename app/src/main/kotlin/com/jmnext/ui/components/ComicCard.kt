package com.jmnext.ui.components

import androidx.compose.ui.res.stringResource
import com.jmnext.R
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import com.jmnext.icons.filled.ChevronRight
import com.jmnext.icons.filled.BrokenImage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import com.jmnext.ui.jmSharedElement
import com.jmnext.data.remote.dto.ListItem
import com.jmnext.ui.theme.jmShape
import com.jmnext.ui.theme.JmTheme
import com.jmnext.ui.theme.JmSpring
import com.jmnext.ui.theme.Radius
import com.jmnext.ui.theme.Spacing
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.runtime.remember
import com.jmnext.ui.jmPressScale
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import com.jmnext.ui.theme.rememberJmMotion
import androidx.compose.runtime.getValue

/** 封面比例固定 3:4 —— 与服务端 `_3x4` 裁切一致，占位与实图之间不会跳变。 */
private const val COVER_RATIO = 3f / 4f

/**
 * 卡片尺寸。
 *
 * 原来横向行用 108dp：360dp 宽的屏上正好排三张，封面只有拇指盖大，标题挤成两行 11.5sp，
 * 整屏看下来是「很多很小的方块」。改成 132dp 后一行露出约 2.5 张（第三张切一半），
 * 既是常见的封面流节奏，也让封面大到能看清画面。
 *
 * 网格则用 [grid]：两列、封面约 150dp。
 */
object CardSizes {
    /** 首页推荐区横向滚动的卡片宽度 */
    val row: Dp = 132.dp

    /** 网格（分类 / 搜索结果格 / 分区更多 / 周刊 / 画师作品）的单格最小宽度 */
    val grid: Dp = 148.dp
}

/**
 * 竖版漫画卡片：封面 + 标题 + 作者。用于首页推荐区的横向滚动。
 *
 * 整卡可点（而不是只有封面可点）—— 拇指操作时文字区域往往更好命中。
 */
@Composable
fun ComicCard(
    item: ListItem,
    coverUrl: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = CardSizes.row,
    /**
     * 共享元素键：给了值，封面就会在导航前后**沿它前后两个位置插值**
     * （列表里的封面矩形 → 详情页的封面矩形），而不是跟页面一起被淡掉。
     * 见 [com.jmnext.ui.jmSharedElement]。
     */
    sharedKey: String? = null,
    /**
     * 你追的这部**在我上次读过之后又更新了**（1.5.3）。
     * 判定见 [com.jmnext.data.SerialUpdates] —— 比时间戳，零额外请求。
     * 默认 false：不影响任何现有调用点。
     */
    updated: Boolean = false,
    /** 长按动作：列表里长按出「屏蔽本作 / 屏蔽作者」。 */
    onLongClick: (() -> Unit)? = null,
) {
    // 进入动画：首次组合时从「下方 12dp + 透明」到位（listEnter token）。
    // 只在首次出现时播一次（remember 记忆），滚动复用不会再触发，避免网格闪动。
    var jmAppeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { jmAppeared = true }
    val jmEnter = rememberJmMotion().listEnter
    val jmEnterAlpha by animateFloatAsState(if (jmAppeared) 1f else 0f, jmEnter.tween(), label = "jmEnterAlpha")
    val jmEnterShift by animateFloatAsState(if (jmAppeared) 0f else 12f, jmEnter.tween(), label = "jmEnterShift")
    // 按压反馈与 ripple 共用同一个 interactionSource，否则两者会互抢事件
    val jmPressInteraction = remember { MutableInteractionSource() }
    val c = JmTheme.colors
    Column(
        modifier = modifier
            .width(width)
            .graphicsLayer {
                alpha = jmEnterAlpha
                translationY = jmEnterShift
            }
            .clip(jmShape(Radius.lg))
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(
                        interactionSource = jmPressInteraction,
                        indication = LocalIndication.current,
                        onLongClick = onLongClick,
                        onClick = onClick,
                    )
                } else {
                    Modifier.clickable(
                        interactionSource = jmPressInteraction,
                        indication = LocalIndication.current,
                        onClick = onClick,
                    )
                }
            )
            .jmPressScale(jmPressInteraction)
            .padding(bottom = Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        // 封面外面套一层 Box：更新标记要压在封面上，而不是把封面往下挤
        Box {
            Cover(
                url = coverUrl,
                contentDescription = item.name,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(COVER_RATIO)
                    .jmSharedElement(sharedKey)
                    .clip(jmShape(Radius.lg)),
            )
            if (updated) {
                // 角标放在左上：右下角是阅读进度的常见位置，且左上离封面主体最远、最不挡画面
                Text(
                    text = stringResource(R.string.common_updated),
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textOnAccent,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(Spacing.xs)
                        .clip(RoundedCornerShape(Radius.sm))
                        .background(c.accent)
                        .padding(horizontal = Spacing.xs, vertical = 2.dp),
                )
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
        ) {
            Text(
                text = item.name.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = c.text,
                // 固定两行：标题有一行有两行的话，下面的作者行会跟着上下跳，
                // 一整排卡片看起来就是参差不齐的（真机上实测行高 27/33/75px 三种）。
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            // 作者行同样占位：没有作者时留空也不塌陷，保持同一排卡片等高
            Text(
                text = item.author ?: item.category?.title.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = c.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 横向漫画条目：左封面右文字。用于纵向列表（最新、搜索结果）。
 */
@Composable
fun ComicRow(
    item: ListItem,
    coverUrl: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** 尾部操作槽，例如历史列表的删除按钮。为空时布局与原来一致。 */
    trailing: (@Composable () -> Unit)? = null,
    /**
     * 数据来源标记（收藏/历史列表用）：本地库优先于服务端，两者并集展示，
     * 这里把"这条来自哪"如实标出来，避免用户误以为本地条目也同步到了账号。
     */
    badge: String? = null,
    /**
     * 分组模式（HyperOS 列表）：不再给每一行套一张卡片，而是**行本身透明 + 底部 1px 分隔线**，
     * 由外层容器画整块表面。这样一屏列表只有一块玻璃，而不是十几张卡叠在一起。
     */
    grouped: Boolean = false,
    /** 长按动作（仅分组行实现；非分组行沿用 GlassSurface 的点击）。 */
    onLongClick: (() -> Unit)? = null,
) {
    val c = JmTheme.colors
    if (grouped) {
        // 分组行也要有按压反馈：和卡片同一套临界阻尼（HyperOS），只是没有底色变化
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        val scale by animateFloatAsState(
            targetValue = if (pressed) 0.985f else 1f,
            animationSpec = JmSpring.press,
            label = "groupedRowPress",
        )
        Box(
            modifier = modifier
                .fillMaxWidth()
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .then(
                    if (onLongClick != null) {
                        Modifier.combinedClickable(
                            interactionSource = interaction,
                            indication = null,
                            onLongClick = onLongClick,
                            onClick = onClick,
                        )
                    } else {
                        Modifier.clickable(interactionSource = interaction, indication = null, onClick = onClick)
                    }
                )
                .drawBehind {
                    drawLine(
                        color = c.stroke,
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
                .padding(vertical = Spacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Cover(
                    url = coverUrl,
                    contentDescription = item.name,
                    modifier = Modifier
                        .width(56.dp)
                        .aspectRatio(COVER_RATIO)
                        .clip(jmShape(Radius.sm)),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
                ) {
                    Text(
                        text = item.name.orEmpty(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = c.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    item.author?.takeIf { it.isNotBlank() }?.let { author ->
                        Text(
                            text = author,
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    badge?.takeIf { it.isNotBlank() }?.let { label ->
                        Text(text = label, style = MaterialTheme.typography.labelSmall, color = c.accent)
                    }
                }
                trailing?.invoke()
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = c.textTertiary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        return
    }
    GlassSurface(
            cornerRadius = com.jmnext.ui.theme.Radius.lg,
        modifier = modifier.fillMaxWidth(),
        level = GlassLevel.Card,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Cover(
                url = coverUrl,
                contentDescription = item.name,
                modifier = Modifier
                    .width(76.dp)
                    .aspectRatio(COVER_RATIO)
                    .clip(jmShape(Radius.md)),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
            ) {
                Text(
                    text = item.name.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    color = c.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                item.author?.takeIf { it.isNotBlank() }?.let { author ->
                    Text(
                        text = author,
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                item.category?.title?.takeIf { it.isNotBlank() }?.let { CategoryChip(it) }
                badge?.takeIf { it.isNotBlank() }?.let { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = c.accent,
                    )
                }
            }
            trailing?.invoke()
        }
    }
}

/** 分类小标签。[onClick] 非空时可点（详情页的标签用它跳到同标签搜索）。 */
@Composable
fun CategoryChip(
    text: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    /** 长按动作。详情页用「点=搜索，长按=屏蔽」，避免为屏蔽再塞一排按钮。 */
    onLongClick: (() -> Unit)? = null,
    /** 已被屏蔽：弱化显示并画删除线，一眼能看出「这条规则已生效」。 */
    blocked: Boolean = false,
) {
    val c = JmTheme.colors
    // 词库有译名就显示中文名；作者、等级这类不是标签的字符串查不到，原样返回。
    val shown = com.jmnext.ui.LocalTagDisplay.current(text)
    Box(
        modifier = modifier
            .clip(jmShape(Radius.xs))
            .background(if (blocked) c.surfaceSunken else c.accentSoft)
            .then(
                if (onClick != null || onLongClick != null) {
                    Modifier.combinedClickable(
                        onClick = { onClick?.invoke() },
                        onLongClick = onLongClick,
                    )
                } else {
                    Modifier
                }
            )
            .padding(horizontal = Spacing.sm, vertical = Spacing.xxs),
    ) {
        Text(
            text = shown,
            style = MaterialTheme.typography.labelSmall,
            color = if (blocked) c.textTertiary else c.accent,
            textDecoration = if (blocked) TextDecoration.LineThrough else null,
            maxLines = 1,
        )
    }
}

/**
 * 封面图。
 *
 * 用 [SubcomposeAsyncImage] 而不是 `AsyncImage`：首页同时有几十张图，
 * 加载中与失败态若不给统一占位，滚动时会显得很乱。
 * 占位与失败态都填满外部传入的尺寸，因此不会引起布局跳动。
 */
@Composable
private fun Cover(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    SubcomposeAsyncImage(
        model = url,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier,
        loading = { CoverFallback() },
        error = { CoverFallback(showIcon = true) },
    )
}

@Composable
private fun CoverFallback(showIcon: Boolean = false) {
    val c = JmTheme.colors
    Box(
        modifier = Modifier.fillMaxSize().background(c.surfaceSunken),
        contentAlignment = Alignment.Center,
    ) {
        if (showIcon) {
            Icon(
                imageVector = Icons.Filled.BrokenImage,
                contentDescription = null,
                tint = c.textTertiary.copy(alpha = 0.5f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
