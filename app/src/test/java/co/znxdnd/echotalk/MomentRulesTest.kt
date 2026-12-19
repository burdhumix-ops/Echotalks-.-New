package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.moments.MomentRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MomentRulesTest {

    @Test
    fun bodyOver280CharactersIsRefused() {
        assertTrue(MomentRules.isValidBody("x".repeat(280), hasPhoto = false))
        assertFalse(MomentRules.isValidBody("x".repeat(281), hasPhoto = false))
    }

    @Test
    fun replyAllows500AndRefuses501Characters() {
        assertTrue(MomentRules.isValidReply("r".repeat(500)))
        assertFalse(MomentRules.isValidReply("r".repeat(501)))
    }

    @Test
    fun photoAllowsThreeMillionBytesAndRefusesMore() {
        assertTrue(MomentRules.isValidPhotoSize(3_000_000L))
        assertFalse(MomentRules.isValidPhotoSize(3_000_001L))
    }

    @Test
    fun reactionsAreExactlyTheFourExpectedKinds() {
        assertEquals(setOf("like", "laugh", "wow", "heart"), MomentRules.ALLOWED_REACTIONS)
        assertTrue(MomentRules.isValidReaction("heart"))
        assertFalse(MomentRules.isValidReaction("angry"))
    }
}
