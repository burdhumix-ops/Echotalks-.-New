package co.znxdnd.echotalk.auth

import android.content.Context
import co.znxdnd.echotalk.data.remote.SupabaseConfig
import co.znxdnd.echotalk.utils.AppDispatchers
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Outcome of an automatic Firebase-to-Supabase provider sync attempt.
 */
sealed class ProviderSyncOutcome {
    data object Synced : ProviderSyncOutcome()
    data object SkippedUnconfigured : ProviderSyncOutcome()
    data object SkippedNoSession : ProviderSyncOutcome()
    data class Failed(val reason: String) : ProviderSyncOutcome()
}

/**
 * Transport abstraction enabling deterministic JVM unit testing without live HTTP calls.
 */
interface ProviderSyncTransport {
    fun isSupabaseConfigured(): Boolean
    suspend fun currentFirebaseIdToken(): String?
    suspend fun postSyncPayload(
        url: String,
        anonKey: String,
        firebaseIdToken: String,
        jsonBody: String
    ): Result<Int>
}

private class DefaultProviderSyncTransport(private val appContext: Context) : ProviderSyncTransport {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    override fun isSupabaseConfigured(): Boolean = SupabaseConfig.isConfigured

    override suspend fun currentFirebaseIdToken(): String? {
        return try {
            if (FirebaseApp.getApps(appContext).isEmpty()) return null
            val user = FirebaseAuth.getInstance().currentUser ?: return null
            user.getIdToken(false).await()?.token?.takeIf { it.isNotBlank() }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        }
    }

    override suspend fun postSyncPayload(
        url: String,
        anonKey: String,
        firebaseIdToken: String,
        jsonBody: String
    ): Result<Int> = withContext(AppDispatchers.io) {
        try {
            val body = jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType())
            val req = Request.Builder()
                .url(url)
                .header("apikey", anonKey)
                .header("Authorization", "Bearer $firebaseIdToken")
                .post(body)
                .build()
            client.newCall(req).execute().use { resp ->
                Result.success(resp.code)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}

/**
 * Synchronizes newly authenticated or linked Firebase providers (Email Link, Phone Auth)
 * with Supabase's `sync-account` edge function in a non-blocking, idempotent manner.
 */
class FirebaseProviderSync private constructor(context: Context) {

    companion object {
        const val SYNC_TIMEOUT_MS = 10_000L

        @Volatile
        private var instance: FirebaseProviderSync? = null

        fun getInstance(context: Context): FirebaseProviderSync {
            return instance ?: synchronized(this) {
                instance ?: FirebaseProviderSync(context.applicationContext).also { instance = it }
            }
        }

        internal fun resetForTesting() {
            synchronized(this) {
                instance = null
            }
        }
    }

    private val defaultTransport = DefaultProviderSyncTransport(context)

    @Volatile
    internal var transportForTesting: ProviderSyncTransport? = null

    private val transport: ProviderSyncTransport
        get() = transportForTesting ?: defaultTransport

    suspend fun syncAuthenticatedProvider(
        firebaseUid: String,
        provider: String,
        displayHint: String? = null
    ): ProviderSyncOutcome = withContext(AppDispatchers.io) {
        if (!transport.isSupabaseConfigured()) {
            AuthDiagnostics.logEvent(provider, "sync_skipped_unconfigured")
            return@withContext ProviderSyncOutcome.SkippedUnconfigured
        }
        if (firebaseUid.isBlank()) {
            return@withContext ProviderSyncOutcome.SkippedNoSession
        }
        val idToken = transport.currentFirebaseIdToken()
        if (idToken.isNullOrBlank()) {
            AuthDiagnostics.logEvent(provider, "sync_skipped_no_token")
            return@withContext ProviderSyncOutcome.SkippedNoSession
        }

        val payload = buildJsonObject {
            put("firebaseUid", firebaseUid)
            put("provider", provider)
            if (!displayHint.isNullOrBlank()) {
                put("displayHint", displayHint)
            }
        }.toString()

        val url = "${SupabaseConfig.url.trimEnd('/')}/functions/v1/${SupabaseConfig.EDGE_FN_SYNC_ACCOUNT}"
        return@withContext try {
            val res = withTimeout(SYNC_TIMEOUT_MS) {
                transport.postSyncPayload(
                    url = url,
                    anonKey = SupabaseConfig.publishableKey,
                    firebaseIdToken = idToken,
                    jsonBody = payload
                )
            }
            res.fold(
                onSuccess = { statusCode ->
                    if (statusCode in 200..299) {
                        AuthDiagnostics.logEvent(provider, "sync_success", "HTTP_$statusCode")
                        ProviderSyncOutcome.Synced
                    } else {
                        AuthDiagnostics.logWarning(provider, "sync_http_error", "HTTP_$statusCode")
                        ProviderSyncOutcome.Failed("Server returned HTTP $statusCode.")
                    }
                },
                onFailure = { err ->
                    AuthDiagnostics.logWarning(provider, "sync_failed", err::class.java.simpleName)
                    ProviderSyncOutcome.Failed(err.message ?: "Network error during account sync.")
                }
            )
        } catch (te: TimeoutCancellationException) {
            AuthDiagnostics.logWarning(provider, "sync_timeout")
            ProviderSyncOutcome.Failed("Account sync timed out.")
        }
    }
}
