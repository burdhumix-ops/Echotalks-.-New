package co.znxdnd.echotalk

import co.znxdnd.echotalk.companion.ruby.RubyChatEngine
import co.znxdnd.echotalk.companion.ruby.RubyIntent
import co.znxdnd.echotalk.companion.ruby.RubyMood
import co.znxdnd.echotalk.companion.ruby.RubySpec
import co.znxdnd.echotalk.companion.ruby.RubyState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RubyChatIntentTest {
    @Test
    fun `scripted intents classify accurately and unknown returns exact copy`() {
        assertEquals(RubyIntent.GREETING, RubyChatEngine.classify("Say hi"))
        assertEquals(RubyIntent.HOW_ARE_YOU, RubyChatEngine.classify("How are you?"))
        assertEquals(RubyIntent.STORY, RubyChatEngine.classify("Tell me a story"))
        assertEquals(RubyIntent.WEATHER, RubyChatEngine.classify("🌧"))
        assertEquals(RubyIntent.MUSIC, RubyChatEngine.classify("Play a song"))
        assertEquals(RubyIntent.NOTEBOOK, RubyChatEngine.classify("Show my notebook"))
        assertEquals(RubyIntent.THANKS, RubyChatEngine.classify("thanks!"))
        assertEquals(RubyIntent.GOODBYE, RubyChatEngine.classify("good night"))
        assertEquals(RubyIntent.HELP, RubyChatEngine.classify("who are you"))
        assertEquals(RubyIntent.UNKNOWN, RubyChatEngine.classify("this"))
        assertEquals(RubyIntent.UNKNOWN, RubyChatEngine.classify("think about that"))
        assertEquals(RubyIntent.UNKNOWN, RubyChatEngine.classify("xyzzy quantum toaster"))

        val unknownReply = RubyChatEngine.reply("xyzzy quantum toaster", RubyState(), RubyMood.CALM)
        assertEquals("I'm not sure about that. Tell me more?", unknownReply.text)
        assertEquals(RubySpec.UNKNOWN_REPLY, unknownReply.text)
    }

    @Test
    fun `quick reply chips and delay bounds match specification`() {
        assertEquals(5, RubyChatEngine.quickReplyChips.size)
        assertTrue(RubyChatEngine.MIN_REPLY_DELAY_MS == 1_000L)
        assertTrue(RubyChatEngine.MAX_REPLY_DELAY_MS == 2_000L)
    }
}
