package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.screens.profile.ProfileCompletionRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompletionChecklistTest {
    @Test
    fun checklistHasSixItemsAndHidesWhenAllDoneOrDismissed() {
        val partial = ProfileCompletionRules.items(true, false, true, false, true, false)
        assertEquals(6, partial.size)
        assertTrue(ProfileCompletionRules.shouldShowCard(partial, dismissed = false))
        assertFalse(ProfileCompletionRules.shouldShowCard(partial, dismissed = true))

        val complete = ProfileCompletionRules.items(true, true, true, true, true, true)
        assertFalse(ProfileCompletionRules.shouldShowCard(complete, dismissed = false))
    }
}
