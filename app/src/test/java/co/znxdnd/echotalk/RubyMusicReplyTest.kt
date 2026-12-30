package co.znxdnd.echotalk

import co.znxdnd.echotalk.companion.ruby.RubyChatEngine
import co.znxdnd.echotalk.companion.ruby.RubyIntent
import co.znxdnd.echotalk.companion.ruby.RubyMood
import co.znxdnd.echotalk.companion.ruby.RubyState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RubyMusicReplyTest {
    @Test
    fun musicReplyReflectsRealPlaybackStateHonestly() {
        val state = RubyState()

        val notPlaying = RubyChatEngine.reply(
            rawInput = "Play a song",
            state = state,
            currentMood = RubyMood.CALM,
            isMusicPlaying = false
        )
        assertEquals(RubyIntent.MUSIC, notPlaying.intent)
        assertTrue(notPlaying.text.contains("Nothing is playing", ignoreCase = true))
        assertEquals("Idle", notPlaying.bodyAction)
        assertFalse(notPlaying.smileOpen)

        val playing = RubyChatEngine.reply(
            rawInput = "Play a song",
            state = state,
            currentMood = RubyMood.CALM,
            isMusicPlaying = true
        )
        assertEquals(RubyIntent.MUSIC, playing.intent)
        assertTrue(playing.text.contains("playing right now", ignoreCase = true))
        assertTrue(playing.smileOpen)
    }
}
