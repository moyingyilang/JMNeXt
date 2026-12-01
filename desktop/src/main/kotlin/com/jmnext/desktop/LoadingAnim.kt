package com.jmnext.desktop

/**
 * 加载指示器样式（2.3.3）。与 Android 端的 LoadingAnim 是同一组语义，
 * 之所以不复用：两端 UI 模块分开，shared 层没有 Compose 依赖，硬抽共用要把 Compose 拖进 shared。
 *
 * 默认 Spinner = 现状，升级不改观感。
 */
enum class LoadingAnim(val label: String) {
    Spinner("圆环"),
    ThreeArc("三段弧"),
    Off("关闭"),
}
