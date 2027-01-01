package co.znxdnd.echotalk

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoShapeClippingTest {

    @Test
    fun uiScreensAndComponentsHaveNoNegativeCornerRadii() {
        val roots = listOf(
            File("src/main/java/co/znxdnd/echotalk/ui/screens"),
            File("src/main/java/co/znxdnd/echotalk/ui/components")
        )
        val negativeCornerRegex = Regex("""RoundedCornerShape\(\s*-""")
        var scanned = 0
        roots.forEach { root ->
            root.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
                scanned++
                val text = file.readText()
                assertFalse("Negative RoundedCornerShape found in ${file.path}", negativeCornerRegex.containsMatchIn(text))
            }
        }
        assertTrue("Expected to scan UI Kotlin files", scanned > 0)
    }

    @Test
    fun viewportFadeInDoesNotDistortCardScale() {
        val animSource = File("src/main/java/co/znxdnd/echotalk/ui/components/EchoAnimations.kt").readText()
        assertTrue(animSource.contains("scaledDuration(260)"))
        assertTrue(animSource.contains("scaledDuration(180)") || animSource.contains("scaledDuration(200)"))
        assertFalse(animSource.contains("scaleIn(tween(enterMs"))
    }
}
