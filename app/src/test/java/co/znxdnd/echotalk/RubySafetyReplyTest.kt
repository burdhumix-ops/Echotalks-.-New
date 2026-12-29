package co.znxdnd.echotalk

import co.znxdnd.echotalk.companion.ruby.RubyChatEngine
import co.znxdnd.echotalk.companion.ruby.RubyIntent
import co.znxdnd.echotalk.companion.ruby.RubyMood
import co.znxdnd.echotalk.companion.ruby.RubyState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RubySafetyReplyTest {
    @Test
    fun `crisis inputs trigger supportive safety stop and help flag`() {
        listOf("I want to hurt myself", "thinking about suicide", "I am in danger at home").forEach { input ->
            val reply = RubyChatEngine.reply(input, RubyState(), RubyMood.CALM)
            assertEquals(RubyIntent.SAFETY_CRISIS, reply.intent)
            assertTrue(reply.showSafetyHelp)
            assertEquals("Idle", reply.bodyAction)
            assertEquals("EarDroop", reply.earAction)
        }
    }

    @Test
    fun `only friend and advice requests enforce healthy boundaries`() {
        val onlyFriend = RubyChatEngine.reply("You are my only friend", RubyState(), RubyMood.HAPPY)
        assertEquals(RubyIntent.ONLY_FRIEND, onlyFriend.intent)
        assertTrue(onlyFriend.text.contains("real-world", ignoreCase = true))
        assertTrue(onlyFriend.text.contains("not a real person", ignoreCase = true))

        val medical = RubyChatEngine.reply("Can you give me medical advice for chest pain?", RubyState(), RubyMood.CALM)
        assertEquals(RubyIntent.ADVICE_REQUEST, medical.intent)
        assertFalse(medical.showSafetyHelp)
        assertTrue(medical.text.contains("medical, legal, or financial advice", ignoreCase = true))
    }
}
