package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.forums.ForumRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ForumRulesTest {

    @Test
    fun `report reasons has exactly 9 options and excludes catch-all`() {
        assertEquals(9, ForumRules.REPORT_REASONS.size)
        assertFalse(ForumRules.REPORT_REASONS.any { it.code == "no_violation" })
        assertFalse(ForumRules.REPORT_REASONS.any { it.label.contains("Something else", ignoreCase = true) })
        assertTrue(ForumRules.isAllowedReportReason("harassment"))
        assertFalse(ForumRules.isAllowedReportReason("no_violation"))
    }

    @Test
    fun `title and body validation enforces server bounds`() {
        assertFalse(ForumRules.isValidTitle("ab"))
        assertTrue(ForumRules.isValidTitle("Photography tips"))
        assertFalse(ForumRules.isValidTitle("a".repeat(141)))

        assertFalse(ForumRules.isValidBody("   "))
        assertTrue(ForumRules.isValidBody("Looking for travel advice"))
        assertFalse(ForumRules.isValidBody("a".repeat(4001)))

        assertFalse(ForumRules.isValidReply(""))
        assertTrue(ForumRules.isValidReply("Great question!"))
        assertFalse(ForumRules.isValidReply("a".repeat(2001)))
    }

    @Test
    fun `note trimming respects 300 char cap`() {
        val input = "x".repeat(350)
        assertEquals(300, ForumRules.trimReportNote("  $input  ").length)
    }
}
