package co.znxdnd.echotalk

import co.znxdnd.echotalk.premium.BillingGateway
import co.znxdnd.echotalk.premium.PurchaseMessages
import co.znxdnd.echotalk.premium.PurchaseProcessor
import co.znxdnd.echotalk.premium.PurchaseRecord
import co.znxdnd.echotalk.premium.PurchaseVerificationResult
import co.znxdnd.echotalk.premium.PurchaseVerifier
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PurchaseFlowTest {
    @Test
    fun acknowledgesOnlyOn200VerifiedAndNeverOn409Or503() = runTest {
        val acked = mutableListOf<String>()
        var refreshed = 0
        val messages = mutableListOf<String>()
        val gateway = object : BillingGateway {
            override fun acknowledge(purchaseToken: String, onDone: (Boolean) -> Unit) {
                acked.add(purchaseToken)
                onDone(true)
            }
            override fun queryActivePurchases(onResult: (List<PurchaseRecord>) -> Unit) = onResult(emptyList())
        }

        // 200 verified -> acknowledges and refreshes
        val okProcessor = PurchaseProcessor(
            verifier = object : PurchaseVerifier {
                override suspend fun verify(purchaseToken: String, productId: String) =
                    PurchaseVerificationResult.Verified
            },
            gateway = gateway,
            onVerifiedRefresh = { refreshed++ },
            onMessage = { messages.add(it) }
        )
        okProcessor.process(PurchaseRecord("tok_ok", "echotalk_premium_monthly", true, false))
        assertEquals(listOf("tok_ok"), acked)
        assertEquals(1, refreshed)
        assertEquals(PurchaseMessages.ACTIVE, messages.last())

        // 409 linked -> never acknowledges
        acked.clear()
        val conflictProcessor = PurchaseProcessor(
            verifier = object : PurchaseVerifier {
                override suspend fun verify(purchaseToken: String, productId: String) =
                    PurchaseMessages.fromServerResponse(409, "linked_to_another_account")
            },
            gateway = gateway,
            onVerifiedRefresh = { refreshed++ },
            onMessage = { messages.add(it) }
        )
        conflictProcessor.process(PurchaseRecord("tok_dup", "echotalk_premium_monthly", true, false))
        assertTrue(acked.isEmpty())
        assertEquals(1, refreshed)
        assertEquals(PurchaseMessages.LINKED_TO_OTHER, messages.last())

        // 503 not configured -> never acknowledges
        val unconfiguredProcessor = PurchaseProcessor(
            verifier = object : PurchaseVerifier {
                override suspend fun verify(purchaseToken: String, productId: String) =
                    PurchaseMessages.fromServerResponse(503, "not_configured")
            },
            gateway = gateway,
            onVerifiedRefresh = { refreshed++ },
            onMessage = { messages.add(it) }
        )
        unconfiguredProcessor.process(PurchaseRecord("tok_503", "echotalk_premium_monthly", true, false))
        assertTrue(acked.isEmpty())
        assertEquals(PurchaseMessages.NOT_CONFIGURED, messages.last())
    }
}
