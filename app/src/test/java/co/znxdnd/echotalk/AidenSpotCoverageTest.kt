package co.znxdnd.echotalk

import co.znxdnd.echotalk.companion.interaction.ScreenSpotRegistry
import org.junit.Assert.assertTrue
import org.junit.Test

class AidenSpotCoverageTest {
    @Test
    fun everyMainScreenRegistersAtLeastEightDistinctSpots() {
        val screens = listOf("profile", "dms", "discover", "rooms", "arcade", "ai", "settings")
        screens.forEach { screenId ->
            val spots = ScreenSpotRegistry.spotsForScreen(screenId, viewportW = 1080f, viewportH = 2400f)
            assertTrue("Screen $screenId must have >= 8 spots", spots.size >= ScreenSpotRegistry.MIN_SPOTS_PER_SCREEN)
            assertTrue("Spot IDs on $screenId must be unique", spots.map { it.id }.toSet().size == spots.size)
            assertTrue(
                "Screen $screenId should include left edge (~18%) and right edge (~82%)",
                spots.any { it.id.endsWith("edge_left") } && spots.any { it.id.endsWith("edge_right") }
            )
            assertTrue(
                "Screen $screenId should include bottom bar chevron spot",
                spots.any { it.id.endsWith("bar_chevron") }
            )
        }
    }
}
