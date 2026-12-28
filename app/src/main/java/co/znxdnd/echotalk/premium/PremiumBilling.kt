package co.znxdnd.echotalk.premium

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.utils.AppDispatchers
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import io.github.jan.supabase.functions.functions
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object PremiumProducts {
    const val MONTHLY = "echotalk_premium_monthly"
    const val YEARLY = "echotalk_premium_yearly"
    val ALL = listOf(MONTHLY, YEARLY)
}

sealed interface PurchaseVerificationResult {
    data object Verified : PurchaseVerificationResult
    data object LinkedToAnotherAccount : PurchaseVerificationResult
    data object NotConfigured : PurchaseVerificationResult
    data class Failed(val reason: String) : PurchaseVerificationResult
}

object PurchaseMessages {
    const val CHECKING = "Checking your purchase…"
    const val ACTIVE = "Premium is active"
    const val LINKED_TO_OTHER = "This Google Play purchase is already used by another EchoTalk account."
    const val NOT_CONFIGURED = "Premium purchases aren't set up yet."
    const val COULD_NOT_VERIFY = "We couldn't verify this purchase right now. Please try again."
    const val RESTORING = "Restoring purchases…"
    const val RESTORE_DONE = "Purchases checked."

    fun forResult(result: PurchaseVerificationResult): String = when (result) {
        PurchaseVerificationResult.Verified -> ACTIVE
        PurchaseVerificationResult.LinkedToAnotherAccount -> LINKED_TO_OTHER
        PurchaseVerificationResult.NotConfigured -> NOT_CONFIGURED
        is PurchaseVerificationResult.Failed -> result.reason.ifBlank { COULD_NOT_VERIFY }
    }

    fun fromServerResponse(statusCode: Int, body: String): PurchaseVerificationResult = when {
        statusCode in 200..299 -> PurchaseVerificationResult.Verified
        statusCode == 409 && body.contains("linked_to_another_account", ignoreCase = true) ->
            PurchaseVerificationResult.LinkedToAnotherAccount
        statusCode == 503 && body.contains("not_configured", ignoreCase = true) ->
            PurchaseVerificationResult.NotConfigured
        statusCode == 503 -> PurchaseVerificationResult.NotConfigured
        else -> PurchaseVerificationResult.Failed(COULD_NOT_VERIFY)
    }
}

interface PurchaseVerifier {
    suspend fun verify(purchaseToken: String, productId: String): PurchaseVerificationResult
}

object SupabasePurchaseVerifier : PurchaseVerifier {
    override suspend fun verify(purchaseToken: String, productId: String): PurchaseVerificationResult {
        return runCatching {
            val response = SupabaseClientProvider.requireClient().functions.invoke(
                function = "premium-verify-purchase",
                body = buildJsonObject {
                    put("purchase_token", purchaseToken)
                    put("product_id", productId)
                }
            )
            val body = runCatching { response.bodyAsText() }
                .onFailure { err -> Log.w("PremiumBilling", "Failed to read purchase verification response body", err) }
                .getOrDefault("")
            PurchaseMessages.fromServerResponse(response.status.value, body)
        }.getOrElse { err ->
            Log.w("PremiumBilling", "Purchase verification request failed", err)
            PurchaseVerificationResult.Failed(PurchaseMessages.COULD_NOT_VERIFY)
        }
    }
}

interface BillingGateway {
    fun acknowledge(purchaseToken: String, onDone: (Boolean) -> Unit)
    fun queryActivePurchases(onResult: (List<PurchaseRecord>) -> Unit)
}

data class PurchaseRecord(
    val purchaseToken: String,
    val productId: String,
    val isPurchased: Boolean,
    val isAcknowledged: Boolean
)

/**
 * Pure verification + acknowledgement coordinator used by [PremiumBilling] and unit tests.
 */
class PurchaseProcessor(
    private val verifier: PurchaseVerifier,
    private val gateway: BillingGateway,
    private val onVerifiedRefresh: suspend () -> Unit,
    private val onMessage: (String) -> Unit
) {
    suspend fun process(record: PurchaseRecord): PurchaseVerificationResult? {
        if (!record.isPurchased) return null
        onMessage(PurchaseMessages.CHECKING)
        val result = verifier.verify(record.purchaseToken, record.productId)
        onMessage(PurchaseMessages.forResult(result))
        if (result == PurchaseVerificationResult.Verified) {
            if (!record.isAcknowledged) {
                gateway.acknowledge(record.purchaseToken) {}
            }
            onVerifiedRefresh()
        }
        return result
    }
}

class PremiumBilling(
    private val context: Context,
    private val repository: PremiumRepository,
    private val scope: CoroutineScope,
    private val verifier: PurchaseVerifier = SupabasePurchaseVerifier
) : BillingGateway {

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage

    private val _productDetails = MutableStateFlow<List<ProductDetails>>(emptyList())
    val productDetails: StateFlow<List<ProductDetails>> = _productDetails

    private val billing: BillingClient = BillingClient.newBuilder(context)
        .setListener { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
                purchases.forEach { handlePurchase(it) }
            }
        }
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
        )
        .build()

    private val processor = PurchaseProcessor(
        verifier = verifier,
        gateway = this,
        onVerifiedRefresh = { repository.refresh(force = true) },
        onMessage = { _statusMessage.value = it }
    )

    fun connect(onReady: (Boolean) -> Unit = {}) {
        billing.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                val ok = result.responseCode == BillingClient.BillingResponseCode.OK
                if (ok) queryProducts()
                onReady(ok)
            }

            override fun onBillingServiceDisconnected() = Unit
        })
    }

    fun queryProducts() {
        val products = PremiumProducts.ALL.map { id ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(id)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder().setProductList(products).build()
        billing.queryProductDetailsAsync(params) { result, details ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                _productDetails.value = details
            }
        }
    }

    fun buy(activity: Activity, details: ProductDetails, offerToken: String) {
        val product = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .setOfferToken(offerToken)
            .build()
        val flow = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(product))
            .build()
        billing.launchBillingFlow(activity, flow)
    }

    fun restore(onDone: () -> Unit = {}) {
        _statusMessage.value = PurchaseMessages.RESTORING
        queryActivePurchases { records ->
            scope.launch(AppDispatchers.io) {
                records.forEach { processor.process(it) }
                repository.refresh(force = true)
                if (_statusMessage.value == PurchaseMessages.RESTORING) {
                    _statusMessage.value = PurchaseMessages.RESTORE_DONE
                }
                onDone()
            }
        }
    }

    override fun queryActivePurchases(onResult: (List<PurchaseRecord>) -> Unit) {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
        billing.queryPurchasesAsync(params) { _, purchases ->
            onResult(
                purchases.map {
                    PurchaseRecord(
                        purchaseToken = it.purchaseToken,
                        productId = it.products.firstOrNull().orEmpty(),
                        isPurchased = it.purchaseState == Purchase.PurchaseState.PURCHASED,
                        isAcknowledged = it.isAcknowledged
                    )
                }
            )
        }
    }

    override fun acknowledge(purchaseToken: String, onDone: (Boolean) -> Unit) {
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchaseToken)
            .build()
        billing.acknowledgePurchase(params) { result ->
            onDone(result.responseCode == BillingClient.BillingResponseCode.OK)
        }
    }

    private fun handlePurchase(purchase: Purchase) {
        val record = PurchaseRecord(
            purchaseToken = purchase.purchaseToken,
            productId = purchase.products.firstOrNull().orEmpty(),
            isPurchased = purchase.purchaseState == Purchase.PurchaseState.PURCHASED,
            isAcknowledged = purchase.isAcknowledged
        )
        scope.launch(AppDispatchers.io) {
            processor.process(record)
        }
    }

    fun openManageSubscriptions(activityContext: Context = context) {
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/account/subscriptions?package=${activityContext.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { activityContext.startActivity(intent) }
            .onFailure { err -> Log.w("PremiumBilling", "Failed to open Play Store subscriptions screen", err) }
    }

    fun endConnection() {
        runCatching { billing.endConnection() }
            .onFailure { err -> Log.w("PremiumBilling", "Failed to end billing client connection", err) }
    }
}
