package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.screens.profile.ProfileCompletionRules
import org.junit.Assert.assertEquals
import org.junit.Test

class CompletionProgressTest {
    @Test
    fun progressRingFractionTracksCompletedChecklistItems() {
        assertEquals(0f, ProfileCompletionRules.completionFraction(ProfileCompletionRules.items(false, false, false, false, false, false)), 0.001f)
        assertEquals(0.5f, ProfileCompletionRules.completionFraction(ProfileCompletionRules.items(true, true, true, false, false, false)), 0.001f)
        assertEquals(1f, ProfileCompletionRules.completionFraction(ProfileCompletionRules.items(true, true, true, true, true, true)), 0.001f)
    }
}
