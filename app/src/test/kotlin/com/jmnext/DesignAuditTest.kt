package com.jmnext

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 设计系统审计（2.3.4.x）：防止 UI 层绕开 token 自己画。
 *
 * 背景见 `docs/DESIGN-SYSTEM.md`：用户反馈"功能都全了，但像拼出来的"。
 * 根因之一是页面各自写死颜色/圆角/时长；token 化之后这类写法必须只出现在
 * 定义处（`ui/theme/`）或白名单里。
 */
class DesignAuditTest {

    private val rootDir = File("src/main/kotlin")

    /** 允许写颜色字面量的文件（相对 app/src/main/kotlin/），每条都要有理由。 */
    private val colorAllowed = mapOf(
        "com/jmnext/ui/components/AmbientBackdrop.kt" to "环境底的内置渐变端点，属于材质定义而非语义色",
    )

    /** 圆角字面量只允许在 theme 里（Radius 定义处）。 */
    private val shapePattern = Regex("""RoundedCornerShape\(\s*[0-9]""")

    /** 间距必须走 Spacing token（4dp 栅格）。 */
    private val spacingPattern = Regex("""spacedBy\([0-9]+\.dp\)|\.padding\([0-9]+\.dp\)""")
    private val colorPattern = Regex("""Color\(0x[0-9A-Fa-f]{8}\)""")

    @Test
    fun uiLayerUsesTokensOnly() {
        assertTrue("找不到源码目录：${rootDir.absolutePath}", rootDir.isDirectory)
        val colorOffenders = mutableListOf<String>()
        val shapeOffenders = mutableListOf<String>()
        val spacingOffenders = mutableListOf<String>()

        rootDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { f ->
            val rel = f.relativeTo(rootDir).invariantSeparatorsPath
            if (rel.startsWith("com/jmnext/ui/theme/")) return@forEach
            f.readLines().forEachIndexed { i, line ->
                val t = line.trimStart()
                val isComment = t.startsWith("//") || t.startsWith("*") || t.startsWith("/*")
                if (isComment) return@forEachIndexed
                if (!colorAllowed.containsKey(rel) && colorPattern.containsMatchIn(line)) {
                    colorOffenders += "$rel:${i + 1}  ${line.trim()}"
                }
                if (shapePattern.containsMatchIn(line)) {
                    shapeOffenders += "$rel:${i + 1}  ${line.trim()}"
                }
                if (spacingPattern.containsMatchIn(line)) {
                    spacingOffenders += "$rel:${i + 1}  ${line.trim()}"
                }
            }
        }

        assertTrue(
            "UI 层出现了颜色字面量，应改用 JmTheme.colors：\n" + colorOffenders.joinToString("\n"),
            colorOffenders.isEmpty(),
        )
        assertTrue(
            "UI 层出现了写死的圆角，应改用 Radius.*：\n" + shapeOffenders.joinToString("\n"),
            shapeOffenders.isEmpty(),
        )
        assertTrue(
            "UI 层出现了写死的间距，应改用 Spacing.*：\n" + spacingOffenders.joinToString("\n"),
            spacingOffenders.isEmpty(),
        )
    }
}
