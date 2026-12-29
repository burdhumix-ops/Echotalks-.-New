package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.screens.profile.ProfileDetailRules
import org.junit.Assert.assertEquals
import org.junit.Test

class LanguageChipTest {
    @Test
    fun interestAndLanguageChipsCapAtSix() {
        assertEquals(6, ProfileDetailRules.MAX_CHIPS)
    }
}
