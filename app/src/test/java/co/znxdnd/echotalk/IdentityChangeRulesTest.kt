package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.identity.IdentityChangeRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IdentityChangeRulesTest {

    @Test
    fun canEdit_allowsInitialSetAndOnePostSetupChangeOnly() {
        assertTrue(IdentityChangeRules.canEdit(hasBeenSet = false, changesUsed = 0))
        assertTrue(IdentityChangeRules.canEdit(hasBeenSet = true, changesUsed = 0))
        assertFalse(IdentityChangeRules.canEdit(hasBeenSet = true, changesUsed = 1))
        assertFalse(IdentityChangeRules.canEdit(hasBeenSet = true, changesUsed = 2))
    }

    @Test
    fun helperText_reflectsRemainingChangeBudget() {
        assertEquals(
            "You can set this once. After that you can change it one time from Settings.",
            IdentityChangeRules.helperText(hasBeenSet = false, changesUsed = 0)
        )
        assertEquals(
            "You can change this one more time. After that it is locked.",
            IdentityChangeRules.helperText(hasBeenSet = true, changesUsed = 0)
        )
        assertEquals(
            "This is locked. Contact support if you need a change.",
            IdentityChangeRules.helperText(hasBeenSet = true, changesUsed = 1)
        )
    }

    @Test
    fun errorMessage_mapsServerConstraintAndLimitExceptions() {
        assertEquals(
            "You have already used your one change to age.",
            IdentityChangeRules.errorMessage("P0001: AGE_CHANGE_LIMIT_REACHED")
        )
        assertEquals(
            "You have already used your one change to country.",
            IdentityChangeRules.errorMessage("P0001: COUNTRY_CHANGE_LIMIT_REACHED")
        )
        assertEquals(
            "Age must be between 18 and 120.",
            IdentityChangeRules.errorMessage("23514: Age must be between 18 and 120")
        )
        assertEquals(
            "Please choose a country from the list.",
            IdentityChangeRules.errorMessage("23514: Country code must be two letters")
        )
        assertNull(IdentityChangeRules.errorMessage("Other error"))
        assertNull(IdentityChangeRules.errorMessage(null))
    }
}
