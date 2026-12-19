package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.experience.ExperienceFeatureRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FriendshipWeatherLabelTest {

    @Test
    fun weatherWordsMatchSpec() {
        assertEquals("Warm lately", ExperienceFeatureRules.friendshipWeatherLabel("warm"))
        assertEquals("Steady", ExperienceFeatureRules.friendshipWeatherLabel("steady"))
        assertEquals("Quiet for a while", ExperienceFeatureRules.friendshipWeatherLabel("quiet"))
        assertNull(ExperienceFeatureRules.friendshipWeatherLabel("unknown"))
        assertNull(ExperienceFeatureRules.friendshipWeatherLabel(null))
    }

    @Test
    fun lastTalkedPhrasesContainNoDigits() {
        val testDays = listOf(0, 1, 2, 3, 6, 7, 30, 100)
        for (day in testDays) {
            val label = ExperienceFeatureRules.friendshipLastTalkedLabel(day)
            assertNotNull("Expected label for day=$day", label)
            assertFalse("Label must not contain digits: $label", label!!.any { it.isDigit() })
        }
        assertEquals("You last talked today", ExperienceFeatureRules.friendshipLastTalkedLabel(0))
        assertEquals("Yesterday", ExperienceFeatureRules.friendshipLastTalkedLabel(1))
        assertEquals("A few days ago", ExperienceFeatureRules.friendshipLastTalkedLabel(2))
        assertEquals("A while ago", ExperienceFeatureRules.friendshipLastTalkedLabel(7))
    }
}
