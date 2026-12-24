package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TextShapeTest {
    private fun load(rel: String): String =
        (File(rel).takeIf { it.exists() } ?: File("app/$rel")).readText()

    @Test
    fun part2DesignAndLayoutFilesContainNoNonUniformScale() {
        val files = listOf(
            "src/main/java/co/znxdnd/echotalk/ui/design/EchoComponents.kt",
            "src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2NavAndTopBar.kt",
            "src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2ChatComponents.kt",
            "src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2ProfileComponents.kt",
            "src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2MusicDiscoverNotif.kt",
            "src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2AuthOnboarding.kt",
            "src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2Theme.kt"
        )
        files.forEach { path ->
            val src = load(path)
            assertTrue("Unexpected scaleX in $path", !src.contains("scaleX"))
            assertTrue("Unexpected scaleY in $path", !src.contains("scaleY"))
        }
    }

    @Test
    fun themeGroupHeaderTiltZoomUsesUniformScaleOnArtworkOnly() {
        val src = load("src/main/java/co/znxdnd/echotalk/ui/components/ThemeGroupHeader.kt")
        assertTrue(src.contains("scaleX = 1.14f"))
        assertTrue(src.contains("scaleY = 1.14f"))
    }
}
