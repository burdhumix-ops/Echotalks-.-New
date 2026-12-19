package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.letters.LetterRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LetterRulesTest {

    @Test
    fun `prompts count is 12 and draft delay and body cap match spec`() {
        assertEquals(12, LetterRules.PROMPTS.size)
        assertEquals(2000L, LetterRules.DRAFT_DELAY_MS)
        assertEquals(10000, LetterRules.MAX_BODY)
    }

    @Test
    fun `body validation and clamping enforce 10000 chars`() {
        assertFalse(LetterRules.isValidBody("   "))
        assertTrue(LetterRules.isValidBody("Hello old friend"))
        val oversized = "x".repeat(10050)
        assertFalse(LetterRules.isValidBody(oversized))
        assertEquals(10000, LetterRules.clampBody(oversized).length)
    }

    @Test
    fun `letter report reasons has 9 entries without catch-all`() {
        assertEquals(9, LetterRules.REPORT_REASONS.size)
        assertTrue(LetterRules.REPORT_REASONS.none { it.code == "no_violation" })
        assertTrue(LetterRules.REPORT_REASONS.none { it.label.contains("Something else", ignoreCase = true) })
        assertTrue(LetterRules.isAllowedReportReason("spam_abuse"))
        assertFalse(LetterRules.isAllowedReportReason("no_violation"))
    }
}
