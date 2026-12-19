package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.experience.ExperienceFeatureRules
import co.znxdnd.echotalk.data.experience.ExperienceToggleKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExperienceFeatureRulesTest {

    @Test
    fun allTenServerKeysPresentAndExact() {
        val expected = setOf(
            "friendship_weather",
            "mood_boards",
            "time_capsules",
            "quiet_room_invites",
            "room_playlists",
            "seasonal_look",
            "discover_reasons",
            "thanks_received",
            "quick_reply_notifications",
            "conversation_starters"
        )
        assertEquals(10, ExperienceFeatureRules.allowedKeys.size)
        assertEquals(expected, ExperienceFeatureRules.allowedKeys.toSet())
    }

    @Test
    fun defaultsMatchServerAndSeasonalLookIsFalse() {
        assertFalse(ExperienceFeatureRules.defaults.getValue(ExperienceToggleKeys.SEASONAL_LOOK))
        for (key in ExperienceFeatureRules.allowedKeys) {
            if (key != ExperienceToggleKeys.SEASONAL_LOOK) {
                assertTrue("Expected $key default true", ExperienceFeatureRules.defaults.getValue(key))
            }
        }
    }

    @Test
    fun missingSavedKeyFallsBackToDefault() {
        val partial = mapOf(ExperienceToggleKeys.MOOD_BOARDS to false)
        assertFalse(ExperienceFeatureRules.isEnabled(partial, ExperienceToggleKeys.MOOD_BOARDS))
        assertTrue(ExperienceFeatureRules.isEnabled(partial, ExperienceToggleKeys.FRIENDSHIP_WEATHER))
        assertFalse(ExperienceFeatureRules.isEnabled(partial, ExperienceToggleKeys.SEASONAL_LOOK))
    }

    @Test
    fun changedKeysReturnsOnlyDiff() {
        val prev = ExperienceFeatureRules.defaults
        val next = prev + (ExperienceToggleKeys.SEASONAL_LOOK to true) + (ExperienceToggleKeys.TIME_CAPSULES to false)
        val diff = ExperienceFeatureRules.changedKeys(prev, next)
        assertEquals(
            mapOf(
                ExperienceToggleKeys.TIME_CAPSULES to false,
                ExperienceToggleKeys.SEASONAL_LOOK to true
            ),
            diff
        )
    }
}
