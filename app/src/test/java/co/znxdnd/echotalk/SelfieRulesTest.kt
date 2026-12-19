package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.verification.SelfieFiles
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SelfieRulesTest {

    @Test
    fun isValidSelfiePath_validatesUserIdPrefixAndTraversal() {
        val userId = "user_abc_123"

        // Correct path starting with user id
        assertTrue(SelfieFiles.isValidSelfiePath("user_abc_123/selfie_1.webp", userId))

        // Path not starting with user id rejected
        assertFalse(SelfieFiles.isValidSelfiePath("other_user/selfie_1.webp", userId))
        assertFalse(SelfieFiles.isValidSelfiePath("selfie_1.webp", userId))
        assertFalse(SelfieFiles.isValidSelfiePath("", userId))

        // Path traversal attempts rejected
        assertFalse(SelfieFiles.isValidSelfiePath("user_abc_123/../other.webp", userId))
    }

    @Test
    fun isAllowedSelfieSize_respectsMaxOneMillionBytes() {
        // 1,000,000 bytes allowed
        assertTrue(SelfieFiles.isAllowedSelfieSize(1_000_000L))
        assertTrue(SelfieFiles.isAllowedSelfieSize(500_000L))
        assertTrue(SelfieFiles.isAllowedSelfieSize(1L))

        // 1,000,001 bytes rejected
        assertFalse(SelfieFiles.isAllowedSelfieSize(1_000_001L))
        assertFalse(SelfieFiles.isAllowedSelfieSize(2_000_000L))
        assertFalse(SelfieFiles.isAllowedSelfieSize(0L))
        assertFalse(SelfieFiles.isAllowedSelfieSize(-10L))
    }

    @Test
    fun isValidRejectionReason_respects300CharLimit() {
        // Valid 300 character reason allowed
        val reason300 = "a".repeat(300)
        assertTrue(SelfieFiles.isValidRejectionReason(reason300))

        // Valid shorter reason allowed
        assertTrue(SelfieFiles.isValidRejectionReason("Face is not clearly visible."))

        // 301 characters rejected
        val reason301 = "a".repeat(301)
        assertFalse(SelfieFiles.isValidRejectionReason(reason301))

        // Empty reason rejected
        assertFalse(SelfieFiles.isValidRejectionReason(""))
        assertFalse(SelfieFiles.isValidRejectionReason("   "))
    }
}
