package com.jmnext.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import com.jmnext.ui.LocalTagBlocker

/**
 * 列表页的标签屏蔽小工具（2.3.3 起抽出来，避免每加一个列表就抄一遍）。
 *
 * 判定是**异步**的：列表接口不给标签，[com.jmnext.data.TagBlockResolver] 在条目可见时
 * 后台取一次详情。所以这里只负责「订阅命中集合」与「为可见条目发起请求」两件事，
 * 列表本身照旧渲染，只是把命中的 id 滤掉。
 */

/** 订阅当前命中标签规则的作品 id。没有解析器时恒为空集合。 */
@Composable
fun rememberHiddenComicIds(): Set<String> {
    val resolver = LocalTagBlocker.current
    val flow = remember(resolver) { resolver?.hidden ?: MutableStateFlow(emptySet<String>()) }
    val hidden by flow.collectAsStateWithLifecycle()
    return hidden
}

/** 条目可见时请求一次标签判定；没有规则时 resolver 内部直接返回，不发请求。 */
@Composable
fun RequestTagBlock(comicId: String) {
    val resolver = LocalTagBlocker.current
    LaunchedEffect(comicId) { resolver?.request(comicId) }
}
