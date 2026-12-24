package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.design.TouchTarget
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AccessibilityTargetTest {
    private fun load(rel: String): String =
        (File(rel).takeIf { it.exists() } ?: File("app/$rel")).readText()

    @Test
    fun sharedInteractiveComponentsEnforce48dpAndContentDescriptions() {
        assertTrue(TouchTarget.min.value >= 48f)
        val echo = load("src/main/java/co/znxdnd/echotalk/ui/design/EchoComponents.kt")
        assertTrue(echo.contains("TouchTarget.min"))
        assertTrue(echo.contains("minimumInteractiveComponentSize()"))
        assertTrue(echo.contains("contentDescription"))

        val customTheme = load("src/main/java/co/znxdnd/echotalk/ui/components/CustomThemeEditorDialog.kt")
        assertTrue(customTheme.contains("Modifier.size(48.dp)"))
        assertTrue(customTheme.contains("contentDescription = \"Close\""))

        val chat = load("src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2ChatComponents.kt")
        assertTrue(chat.contains("contentDescription = \"More actions\""))
        assertTrue(chat.contains("contentDescription = \"Send\""))
    }
}
