package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GlassHeadersConsistencyTest {
    private fun readSource(relativePath: String): String = listOf(
        File("src/main/java/$relativePath"),
        File("app/src/main/java/$relativePath")
    ).first { it.exists() }.readText()

    @Test
    fun mainScreensUseConsistentGlassHeaderStylingAndMomentsRetries() {
        val moments = readSource("co/znxdnd/echotalk/ui/screens/moments/MomentsScreen.kt")
        val discover = readSource("co/znxdnd/echotalk/ui/screens/DiscoverScreen.kt")
        val rooms = readSource("co/znxdnd/echotalk/ui/screens/RoomsScreen.kt")
        val inbox = readSource("co/znxdnd/echotalk/ui/screens/dms/DmInboxPane.kt")

        assertTrue(moments.contains("EchoGlassTopBar"))
        assertTrue(moments.contains("retryWithBackoff"))
        assertTrue(discover.contains("COMPACT_BAR_SURFACE_ALPHA"))
        assertTrue(rooms.contains("COMPACT_BAR_SURFACE_ALPHA"))
        assertTrue(rooms.contains("rooms_glass_header"))
        assertTrue(inbox.contains("COMPACT_BAR_SURFACE_ALPHA"))
        assertTrue(inbox.contains("inbox_glass_header"))
    }
}
