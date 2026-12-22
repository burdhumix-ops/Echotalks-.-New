package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.SoundscapeMode
import co.znxdnd.echotalk.ui.components.SoundscapePlayer
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Acceptance test for P4.2: Ambient soundscapes stop immediately when the app goes to background.
 */
class AmbientStopsOnBackgroundTest {

    @Test
    fun stopResetsActiveModeToNone() {
        val player = SoundscapePlayer()
        player.stop()
        assertEquals(SoundscapeMode.NONE, player.activeMode)
    }

    @Test
    fun mainActivityStopsSoundscapeInsideOnStop() {
        val mainActivity = File("src/main/java/co/znxdnd/echotalk/MainActivity.kt")
            .takeIf { it.exists() }
            ?: File("app/src/main/java/co/znxdnd/echotalk/MainActivity.kt")
        val content = mainActivity.readText()
        val onStopBlock = content.substringAfter("override fun onStop()").substringBefore("override fun onResume()")
        assertTrue("Expected soundscapePlayer.stop() inside onStop()", onStopBlock.contains("soundscapePlayer.stop()"))
    }
}
