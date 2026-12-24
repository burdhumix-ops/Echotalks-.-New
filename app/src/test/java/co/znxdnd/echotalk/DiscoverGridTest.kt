package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.part2.DISCOVER_CARD_ASPECT_RATIO
import co.znxdnd.echotalk.ui.components.part2.DISCOVER_GRID_COLUMNS
import co.znxdnd.echotalk.ui.theme.EchoMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DiscoverGridTest {
    @Test
    fun discoverGridIsTwoColumnsWithUniform3To4AspectRatio() {
        assertEquals(2, DISCOVER_GRID_COLUMNS)
        assertEquals(0.75f, DISCOVER_CARD_ASPECT_RATIO, 0.001f)
        assertEquals(0.75f, EchoMetrics.discoverCardAspectRatio, 0.01f)

        val src = (File("src/main/java/co/znxdnd/echotalk/ui/components/discover/DiscoverProfileCard.kt")
            .takeIf { it.exists() } ?: File("app/src/main/java/co/znxdnd/echotalk/ui/components/discover/DiscoverProfileCard.kt"))
            .readText()
        assertTrue(src.contains("EchoMetrics.discoverCardAspectRatio"))
        assertTrue(src.contains("discover_card_reason_"))
        assertTrue(src.contains("MaterialTheme.colorScheme.primary"))
    }
}
