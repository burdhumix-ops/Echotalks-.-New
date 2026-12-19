package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.safety.SafetyCenterRules
import org.junit.Assert.assertEquals
import org.junit.Test

class SafetyCenterRulesTest {

    @Test
    fun statusLabelsMapPendingAndDecidedStates() {
        assertEquals("Under review", SafetyCenterRules.reportStatusLabel("pending"))
        assertEquals("Under review", SafetyCenterRules.reportStatusLabel("under_review"))
        assertEquals("Reviewed", SafetyCenterRules.reportStatusLabel("resolved"))
        assertEquals("Reviewed", SafetyCenterRules.reportStatusLabel("dismissed"))
    }

    @Test
    fun emptyRestrictionsShowsGoodStandingMessage() {
        assertEquals(
            "Your account is in good standing.",
            SafetyCenterRules.accountStandingText(emptyList())
        )
    }
}
