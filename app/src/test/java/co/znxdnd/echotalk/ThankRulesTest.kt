package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.experience.ExperienceFeatureRules
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThankRulesTest {

    @Test
    fun authorCannotThankOwnItem() {
        assertFalse(ExperienceFeatureRules.canSendThank(isAuthor = true, alreadyThanked = false))
    }

    @Test
    fun cannotThankTwice() {
        assertFalse(ExperienceFeatureRules.canSendThank(isAuthor = false, alreadyThanked = true))
    }

    @Test
    fun nonAuthorCanThankOnce() {
        assertTrue(ExperienceFeatureRules.canSendThank(isAuthor = false, alreadyThanked = false))
    }
}
