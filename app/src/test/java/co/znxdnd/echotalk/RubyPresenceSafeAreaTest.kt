package co.znxdnd.echotalk

import co.znxdnd.echotalk.companion.ruby.RubySpec
import co.znxdnd.echotalk.companion.ruby.shouldShowRubyVisitWidget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RubyPresenceSafeAreaTest {
    @Test
    fun `ruby visit widget never overlaps when aiden is visible`() {
        assertFalse(shouldShowRubyVisitWidget(rubyVisitsEnabled = false, aidenOverlayVisible = false))
        assertFalse(shouldShowRubyVisitWidget(rubyVisitsEnabled = false, aidenOverlayVisible = true))
        assertFalse(shouldShowRubyVisitWidget(rubyVisitsEnabled = true, aidenOverlayVisible = true))
        assertTrue(shouldShowRubyVisitWidget(rubyVisitsEnabled = true, aidenOverlayVisible = false))
    }

    @Test
    fun `presence dimensions obey safe area and touch target requirements`() {
        assertEquals(160, RubySpec.CHAT_HEADER_DP)
        assertEquals(72, RubySpec.VISIT_WIDGET_DP)
        assertTrue(RubySpec.FRIENDS_ROW_MIN_DP >= 48)
    }
}
