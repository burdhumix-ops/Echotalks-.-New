package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.theme.EchoMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DiscoverHeaderHeightTest {
    @Test
    fun discoverUses48dpSearchBarAndSingleScrollableFilterRow() {
        assertEquals(48f, EchoMetrics.searchBarHeight.value, 0.01f)
        val src = (File("src/main/java/co/znxdnd/echotalk/ui/screens/DiscoverScreen.kt")
            .takeIf { it.exists() } ?: File("app/src/main/java/co/znxdnd/echotalk/ui/screens/DiscoverScreen.kt"))
            .readText()
        assertTrue(src.contains("EchoMetrics.searchBarHeight"))
        assertTrue(src.contains("discover_filter_chip_row"))
        assertTrue(src.contains("LazyRow("))
    }
}
