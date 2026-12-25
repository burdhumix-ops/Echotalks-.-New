package co.znxdnd.echotalk

import co.znxdnd.echotalk.premium.PurchaseMessages
import co.znxdnd.echotalk.premium.PurchaseVerificationResult
import org.junit.Assert.assertEquals
import org.junit.Test

class PurchaseMessagesTest {
    @Test
    fun mapsVerificationOutcomesToExactClearMessages() {
        assertEquals("Checking your purchase…", PurchaseMessages.CHECKING)
        assertEquals("Premium is active", PurchaseMessages.forResult(PurchaseVerificationResult.Verified))
        assertEquals(
            "This Google Play purchase is already used by another EchoTalk account.",
            PurchaseMessages.forResult(PurchaseMessages.fromServerResponse(409, "linked_to_another_account"))
        )
        assertEquals(
            "Premium purchases aren't set up yet.",
            PurchaseMessages.forResult(PurchaseMessages.fromServerResponse(503, "not_configured"))
        )
    }
}
