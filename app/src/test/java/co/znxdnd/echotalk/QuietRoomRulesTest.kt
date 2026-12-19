package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.experience.ExperienceFeatureRules
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuietRoomRulesTest {

    @Test
    fun allowedAndRefusedDurationsMatchSpec() {
        assertFalse(ExperienceFeatureRules.isQuietRoomDurationAllowed(9))
        assertTrue(ExperienceFeatureRules.isQuietRoomDurationAllowed(10))
        assertTrue(ExperienceFeatureRules.isQuietRoomDurationAllowed(25))
        assertTrue(ExperienceFeatureRules.isQuietRoomDurationAllowed(45))
        assertTrue(ExperienceFeatureRules.isQuietRoomDurationAllowed(60))
        assertTrue(ExperienceFeatureRules.isQuietRoomDurationAllowed(120))
        assertFalse(ExperienceFeatureRules.isQuietRoomDurationAllowed(121))
    }
}
