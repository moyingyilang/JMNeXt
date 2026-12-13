package com.jmnext.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.jmnext.data.remote.dto.ListItem

/**
 * 列表卡片长按后的动作入口。
 *
 * 为什么用 CompositionLocal 而不是给每个列表加回调参数：
 * 卡片长按是**全局一致**的行为（首页、搜索、分类、周刊、收藏…都该一样），
 * 逐页传参会把签名铺满八处，而且任何新列表都会漏接。这里由 [MainActivity] 挂一次，
 * 各页只负责在 `onLongClick` 里调用 [LocalComicActions]。
 */
class ComicActions(private val onShow: (ListItem) -> Unit) {
    /** 打开这张卡片对应的动作菜单。 */
    fun show(item: ListItem) = onShow(item)
}

val LocalComicActions = staticCompositionLocalOf<ComicActions?> { null }

/**
 * 给卡片用的长按回调。
 *
 * CompositionLocal 只能在组合期读，而 `onLongClick` 是个普通 lambda，
 * 所以这里先取好实例再包一层，用法是 `onLongClick = rememberComicLongPress(comic)`。
 */
@Composable
fun rememberComicLongPress(item: ListItem): () -> Unit {
    val actions = LocalComicActions.current
    return androidx.compose.runtime.remember(item, actions) { { actions?.show(item) } }
}

/**
 * 长按卡片弹出的动作菜单。
 *
 * 只放三个最常用的动作：屏蔽本作、屏蔽作者、取消。
 * （点标签跳搜索、标星这些仍留在详情页，避免长按菜单变成第二个详情页。）
 */
@Composable
fun ComicActionDialog(
    item: ListItem,
    onBlockWork: () -> Unit,
    onBlockAuthor: () -> Unit,
    onDismiss: () -> Unit,
) {
    val author = item.author.orEmpty().substringBefore(',').trim()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(item.name.orEmpty().ifBlank { item.id }) },
        text = {
            Text(
                "本子号 ${item.id}" + if (author.isNotEmpty()) "\n作者 $author" else "",
            )
        },
        confirmButton = {
            TextButton(onClick = onBlockWork) { Text("屏蔽本作") }
        },
        dismissButton = {
            if (author.isNotEmpty()) {
                TextButton(onClick = onBlockAuthor) { Text("屏蔽作者") }
            } else {
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        },
    )
}
