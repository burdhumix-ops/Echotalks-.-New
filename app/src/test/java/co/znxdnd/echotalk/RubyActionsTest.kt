package co.znxdnd.echotalk

import co.znxdnd.echotalk.companion.ruby.RubySpec
import co.znxdnd.echotalk.companion.ruby.resolveRubyBodyAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RubyActionsTest {
    @Test
    fun `all six required body actions are registered`() {
        val expected = listOf("Idle", "Wave", "Hop", "Dance", "Stretch", "Read")
        assertEquals(expected, RubySpec.BODY_ACTIONS)
    }

    @Test
    fun `active body actions map cleanly when reduced motion is off`() {
        RubySpec.BODY_ACTIONS.forEach { action ->
            assertEquals(action, resolveRubyBodyAction(action, reducedMotion = false))
        }
        assertTrue(RubySpec.SHAPE_KEYS.containsAll(listOf("Blink", "SmileOpen", "BrowRaise", "BrowFrown")))
    }
}
