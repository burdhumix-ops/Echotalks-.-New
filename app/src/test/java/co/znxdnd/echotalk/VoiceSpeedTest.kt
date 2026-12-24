package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.VOICE_SPEED_OPTIONS
import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceSpeedTest {
    @Test
    fun exposesStandardVoicePlaybackSpeeds() {
        assertEquals(listOf(1.0f, 1.5f, 2.0f), VOICE_SPEED_OPTIONS)
    }
}
