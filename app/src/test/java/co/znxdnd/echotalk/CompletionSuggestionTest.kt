package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.screens.profile.ProfileCompletionRules
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompletionSuggestionTest {
    @Test
    fun emptyBioSuggestionShowsOnlyAfterSevenDaysAndCanBeDismissed() {
        val now = 1_000_000_000_000L
        val sixDaysAgo = now - (ProfileCompletionRules.SEVEN_DAYS_MS - 1_000L)
        val eightDaysAgo = now - (ProfileCompletionRules.SEVEN_DAYS_MS + 1_000L)
        assertFalse(ProfileCompletionRules.shouldShowBioSuggestion(hasBio = false, createdAtMillis = sixDaysAgo, dismissed = false, nowMillis = now))
        assertTrue(ProfileCompletionRules.shouldShowBioSuggestion(hasBio = false, createdAtMillis = eightDaysAgo, dismissed = false, nowMillis = now))
        assertFalse(ProfileCompletionRules.shouldShowBioSuggestion(hasBio = false, createdAtMillis = eightDaysAgo, dismissed = true, nowMillis = now))
        assertFalse(ProfileCompletionRules.shouldShowBioSuggestion(hasBio = true, createdAtMillis = eightDaysAgo, dismissed = false, nowMillis = now))
    }
}
