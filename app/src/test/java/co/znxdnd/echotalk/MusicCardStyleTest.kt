package co.znxdnd.echotalk

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Acceptance test for P4.5 & P4.6: Music cards are borderless (no blue outline),
 * expose 48dp long-press / options target, and display Online only badge for YouTube tracks.
 */
class MusicCardStyleTest {

    @Test
    fun musicChatCardIsBorderlessWithOptionsTargetAndSourceBadge() {
        val adapterFile = File("src/main/java/co/znxdnd/echotalk/ui/components/MusicChatCard.kt")
            .takeIf { it.exists() }
            ?: File("app/src/main/java/co/znxdnd/echotalk/ui/components/MusicChatCard.kt")
        val cardFile = File("src/main/java/co/znxdnd/echotalk/ui/components/MusicMessageCard.kt")
            .takeIf { it.exists() }
            ?: File("app/src/main/java/co/znxdnd/echotalk/ui/components/MusicMessageCard.kt")
        val src = "${adapterFile.readText()}\n${cardFile.readText()}"
        assertFalse("MusicChatCard must not use auroraGlassBorder", src.contains("auroraGlassBorder"))
        assertFalse("MusicChatCard must not draw a blue BorderStroke", src.contains("BorderStroke("))
        assertTrue("Expected border = null on MusicMessageCard Surface", src.contains("border = null"))
        assertTrue("Expected combinedClickable long-press support", src.contains("combinedClickable("))
        assertTrue("Expected 48dp options IconButton", src.contains("music_more_button_"))
        assertTrue("Expected sourcePillLabel badge", src.contains("track.sourcePillLabel()"))
    }

    @Test
    fun soundscapeDialogAndChatDividersHaveNoAuroraBlueBorder() {
        val dialogFile = File("src/main/java/co/znxdnd/echotalk/ui/components/SoundscapeDialog.kt")
            .takeIf { it.exists() }
            ?: File("app/src/main/java/co/znxdnd/echotalk/ui/components/SoundscapeDialog.kt")
        val src = dialogFile.readText()
        assertFalse("SoundscapeDialog must not apply BorderStroke", src.contains("BorderStroke("))
        assertTrue("Expected border = null on SoundscapeDialog", src.contains("border = null"))
    }
}
