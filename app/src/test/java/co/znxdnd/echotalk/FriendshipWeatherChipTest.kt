package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.screens.profile.ProfileDetailRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FriendshipWeatherChipTest {
    @Test
    fun weatherLabelMapsToPlainWordsAndExplainsCalmly() {
        assertEquals("Warm", ProfileDetailRules.weatherWord("sunny"))
        assertEquals("Calm", ProfileDetailRules.weatherWord("calm"))
        assertEquals("Soft rain", ProfileDetailRules.weatherWord("soft_rain"))
        assertTrue(ProfileDetailRules.weatherExplanation("Calm").contains("Calm"))
    }
}
