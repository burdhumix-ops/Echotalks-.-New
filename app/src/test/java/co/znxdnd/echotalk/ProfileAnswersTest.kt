package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.screens.profile.ProfileDetailRules
import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileAnswersTest {
    @Test
    fun profileAnswersCapAtFive() {
        assertEquals(5, ProfileDetailRules.capAnswers(listOf("a", "b", "c", "d", "e", "f", "g")).size)
    }
}
