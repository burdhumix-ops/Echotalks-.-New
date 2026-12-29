package co.znxdnd.echotalk

import co.znxdnd.echotalk.companion.ruby.RubyMood
import co.znxdnd.echotalk.companion.ruby.RubySpec
import co.znxdnd.echotalk.companion.ruby.shouldAnimateEarClip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RubyEarActionsTest {
    @Test
    fun `ear bones and four ear actions match specification`() {
        assertEquals(
            listOf("EarLeft_Base", "EarLeft_Tip", "EarRight_Base", "EarRight_Tip"),
            RubySpec.EAR_BONES
        )
        assertEquals(
            listOf("EarTwitch", "EarPerk", "EarDroop", "EarFlutter"),
            RubySpec.EAR_ACTIONS
        )
    }

    @Test
    fun `every mood maps to a valid ear action and reduced motion freezes ear clips`() {
        RubyMood.entries.forEach { mood ->
            assertTrue(mood.defaultEarAction in RubySpec.EAR_ACTIONS)
        }
        assertTrue(shouldAnimateEarClip(reducedMotion = false))
        assertFalse(shouldAnimateEarClip(reducedMotion = true))
    }
}
