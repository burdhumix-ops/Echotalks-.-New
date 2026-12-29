package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.remote.ProfileDto
import co.znxdnd.echotalk.ui.components.PeopleSearchSpecs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FindableSwitchTest {

    @Test
    fun findableDefaultsTrueAndUsesRequiredPrivacyCopy() {
        val dto = ProfileDto(id = "p1")
        assertTrue(dto.findable)
        assertEquals(
            "Let people find me by username and email",
            PeopleSearchSpecs.FINDABLE_SWITCH_TITLE
        )
        assertEquals(
            "People who have your email can find you. Your email is never shown to them.",
            PeopleSearchSpecs.FINDABLE_SWITCH_SUBTITLE
        )
    }
}
