package co.znxdnd.echotalk

import co.znxdnd.echotalk.companion.ruby.RubyRenderSurface
import co.znxdnd.echotalk.companion.ruby.resolveRubyBodyAction
import co.znxdnd.echotalk.companion.ruby.rubyTargetFps
import co.znxdnd.echotalk.companion.ruby.shouldAnimateEarClip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class RubyReducedMotionTest {
    @Test
    fun `reduced motion suppresses hop dance stretch wave and ear clips`() {
        listOf("Hop", "Dance", "Stretch", "Wave", "Read", "Idle").forEach { action ->
            assertEquals("Idle", resolveRubyBodyAction(action, reducedMotion = true))
        }
        assertFalse(shouldAnimateEarClip(reducedMotion = true))
    }

    @Test
    fun `fps targets match chat friends list and battery saver caps`() {
        assertEquals(60, rubyTargetFps(RubyRenderSurface.CHAT, batterySaver = false))
        assertEquals(30, rubyTargetFps(RubyRenderSurface.FRIENDS_LIST, batterySaver = false))
        assertEquals(15, rubyTargetFps(RubyRenderSurface.CHAT, batterySaver = true))
        assertEquals(15, rubyTargetFps(RubyRenderSurface.FRIENDS_LIST, batterySaver = true))
    }
}
