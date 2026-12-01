package com.jmnext.ui.components

import androidx.annotation.StringRes
import com.jmnext.R

/**
 * 加载指示器的样式（2.3.3 的可选项）。
 *
 * 背景：用户希望「漫画加载指示器改为可选」。原计划写的是「GIF / 三段弧 / 关闭」，
 * 但仓库里**从来没有 GIF 素材**，现有的加载态就是 [androidx.compose.material3.CircularProgressIndicator]
 * 那个圆环 —— 所以第一档落实成「圆环（默认现状）」，而不是凭想象加一个不存在的 GIF。
 * 以后真要放 GIF，在 [LoadingBox] 里加一支即可，枚举与设置项不用改。
 *
 * 默认值取 [Classic]：那是官方 App 的加载动效，也是用户要求"加载图标叫经典"的那一档。
 * 想要原来的圆环可以切到 [Default]。
 */
enum class LoadingAnim(@param:StringRes val labelRes: Int) {
    /** 经典（GIF）：官方 App 那个加载动效，2.3.3 起的默认值。 */
    Classic(R.string.appearance_loading_anim_classic),

    /** 转圈的圆环（2.3.3 之前本应用的样子）。 */
    Default(R.string.appearance_loading_anim_default),

    /** 三段弧（[ThreeArcLoading]）：起止都是三粒圆点，看不出跳格。 */
    ThreeArc(R.string.appearance_loading_anim_three_arc),

    /** 关闭：不画任何指示器，只留内容区（列表类页面自己还有拉动刷新）。 */
    Off(R.string.appearance_loading_anim_off),
}
