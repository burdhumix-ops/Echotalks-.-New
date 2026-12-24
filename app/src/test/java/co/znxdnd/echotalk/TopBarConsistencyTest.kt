package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.theme.EchoMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TopBarConsistencyTest {
    private fun load(rel: String): String =
        (File(rel).takeIf { it.exists() } ?: File("app/$rel")).readText()

    @Test
    fun echoTopBarHeightIs56dpAndBackTargetIs48dp() {
        assertEquals(56f, EchoMetrics.topBarHeight.value, 0.01f)
        val designTopBar = load("src/main/java/co/znxdnd/echotalk/ui/components/design/EchoTopBar.kt")
        assertTrue(designTopBar.contains("statusBarsPadding()"))
        assertTrue(designTopBar.contains("EchoMetrics.topBarHeight"))
        assertTrue(designTopBar.contains("TextOverflow.Ellipsis"))

        val part2TopBar = load("src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2NavAndTopBar.kt")
        assertTrue(part2TopBar.contains("statusBarsPadding()"))
        assertTrue(part2TopBar.contains("height(56.dp)"))
        assertTrue(part2TopBar.contains("TouchTarget.min"))
    }
}
