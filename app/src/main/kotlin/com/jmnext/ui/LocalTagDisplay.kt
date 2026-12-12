package com.jmnext.ui

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 标签显示名解析：原始标签（canonical）→ 给人看的中文名。
 *
 * 只影响**显示**：点标签搜索、屏蔽规则、标签收藏仍然用原始字符串。
 * 没有词库时这里就是恒等函数，界面回退原文，不会因为数据缺失出问题。
 */
val LocalTagDisplay = staticCompositionLocalOf<(String) -> String> { { it } }
