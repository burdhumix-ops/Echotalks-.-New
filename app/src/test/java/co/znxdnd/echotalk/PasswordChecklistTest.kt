package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.part2.PasswordRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordChecklistTest {
    @Test
    fun passwordRuleReportsEveryMissingRequirementInOrder() {
        assertEquals(
            listOf("at least ${PasswordRule.MIN_LENGTH} characters", "a letter", "a number"),
            PasswordRule.missingRequirements("")
        )
        assertEquals(listOf("a number"), PasswordRule.missingRequirements("abcdefgh"))
        assertEquals(listOf("a letter"), PasswordRule.missingRequirements("12345678"))
        assertFalse(PasswordRule.isSatisfied("short1"))
        assertTrue(PasswordRule.firstError("short1")!!.contains("characters"))

        assertTrue(PasswordRule.isSatisfied("EchoTalk2026"))
        assertNull(PasswordRule.firstError("EchoTalk2026"))
    }
}
