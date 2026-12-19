package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.remote.DiscoveryCandidateDto
import co.znxdnd.echotalk.data.remote.ProfileDto
import org.junit.Assert.assertFalse
import org.junit.Test

class NoAutoVerificationTest {

    @Test
    fun `default profile models are not verified`() {
        val profile = ProfileDto(id = "user-1")
        val candidate = DiscoveryCandidateDto(id = "user-2")
        val user = User(id = "user-3", name = "Member")

        assertFalse(profile.isVerified)
        assertFalse(candidate.isVerified)
        assertFalse(user.isVerified)
    }
}
