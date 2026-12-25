package co.znxdnd.echotalk

import co.znxdnd.echotalk.premium.BillingGateway
import co.znxdnd.echotalk.premium.PurchaseProcessor
import co.znxdnd.echotalk.premium.PurchaseRecord
import co.znxdnd.echotalk.premium.PurchaseVerificationResult
import co.znxdnd.echotalk.premium.PurchaseVerifier
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class RestoreFlowTest {
    @Test
    fun restoreProcessesQueriedPurchasesAndRefreshesEntitlements() = runTest {
        var refreshed = 0
        val acked = mutableListOf<String>()
        val existing = listOf(PurchaseRecord("tok_restored", "echotalk_premium_yearly", true, false))
        val gateway = object : BillingGateway {
            override fun acknowledge(purchaseToken: String, onDone: (Boolean) -> Unit) {
                acked.add(purchaseToken)
                onDone(true)
            }
            override fun queryActivePurchases(onResult: (List<PurchaseRecord>) -> Unit) = onResult(existing)
        }
        val processor = PurchaseProcessor(
            verifier = object : PurchaseVerifier {
                override suspend fun verify(purchaseToken: String, productId: String) =
                    PurchaseVerificationResult.Verified
            },
            gateway = gateway,
            onVerifiedRefresh = { refreshed++ },
            onMessage = {}
        )
        gateway.queryActivePurchases { list ->
            assertEquals(1, list.size)
        }
        existing.forEach { processor.process(it) }
        assertEquals(listOf("tok_restored"), acked)
        assertEquals(1, refreshed)
    }
}
