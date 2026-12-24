package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.part2.Part2MusicMetrics
import co.znxdnd.echotalk.ui.theme.EchoMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MusicCardLayoutTest {
    @Test
    fun musicCardUses64dpArtwork12dpCorners12dpThumbAndBorderlessSurface() {
        assertEquals(64f, Part2MusicMetrics.artworkSize.value, 0.01f)
        assertEquals(12f, Part2MusicMetrics.artworkCorner.value, 0.01f)
        assertEquals(12f, Part2MusicMetrics.sliderThumbSize.width.value, 0.01f)
        assertEquals(64f, EchoMetrics.musicArtworkSize.value, 0.01f)
        val src = (File("src/main/java/co/znxdnd/echotalk/ui/components/MusicChatCard.kt")
            .takeIf { it.exists() } ?: File("app/src/main/java/co/znxdnd/echotalk/ui/components/MusicChatCard.kt"))
            .readText()
        assertTrue(src.contains("border = null"))
        assertTrue(src.contains(".size(48.dp)"))
    }
}
