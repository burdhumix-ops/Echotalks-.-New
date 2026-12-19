package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.presence.PresenceRules
import co.znxdnd.echotalk.data.presence.PresenceState
import co.znxdnd.echotalk.data.presence.PresenceVisibility
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PresenceRulesTest {

    @Test
    fun storedStatusValuesMatchServerConstraint() {
        assertEquals(
            listOf("available", "away", "busy", "do_not_disturb"),
            PresenceRules.storedStatusValues
        )
    }

    @Test
    fun nobodyVisibilityHidesChip() {
        val state = PresenceState(
            status = "available",
            text = "Reading",
            online = true,
            visibility = PresenceVisibility.NOBODY.storedValue
        )
        assertFalse(PresenceRules.shouldShowChip(state))
        assertTrue(PresenceRules.shouldShowChip(state.copy(visibility = PresenceVisibility.FRIENDS.storedValue)))
    }

    @Test
    fun customTextIsClampedToSixtyCharacters() {
        val raw = "a".repeat(75)
        val sanitized = PresenceRules.sanitizeCustomText(raw)
        assertEquals(60, sanitized.length)
        assertEquals("hello", PresenceRules.sanitizeCustomText("  hello  "))
    }
}
