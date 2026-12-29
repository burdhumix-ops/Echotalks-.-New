package co.znxdnd.echotalk

import co.znxdnd.echotalk.companion.ruby.RubyLogic
import co.znxdnd.echotalk.companion.ruby.RubySpec
import co.znxdnd.echotalk.companion.ruby.RubyTriggerEvent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RubyReactionTableTest {
    @Test
    fun `every trigger maps to valid actions and non guilt copy`() {
        val guiltTerms = listOf("streak lost", "you abandoned", "disappointed in you", "missed me badly")
        RubyTriggerEvent.entries.forEach { trigger ->
            val r = RubyLogic.reactionFor(trigger)
            assertTrue(r.bodyAction in RubySpec.BODY_ACTIONS)
            assertTrue(r.earAction in RubySpec.EAR_ACTIONS)
            val low = r.line.lowercase()
            guiltTerms.forEach { term -> assertFalse(low.contains(term)) }
        }
    }

    @Test
    fun `cooldowns and daily unprompted action limit are enforced`() {
        assertFalse(RubyLogic.isCooldownElapsed(RubyTriggerEvent.APP_OPEN, 1_000L, 1_000L + 60_000L))
        assertTrue(RubyLogic.isCooldownElapsed(RubyTriggerEvent.APP_OPEN, 1_000L, 1_000L + 30L * 60_000L))
        assertTrue(RubyLogic.isCooldownElapsed(RubyTriggerEvent.SCENE_COMPLETE, 500L, 500L))
        assertTrue(RubyLogic.canRunUnpromptedAction(2))
        assertFalse(RubyLogic.canRunUnpromptedAction(3))
    }
}
