package co.znxdnd.echotalk.auth

import android.content.Context
import co.znxdnd.echotalk.utils.AppDispatchers
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Known sign-in providers linked to the current Firebase account.
 */
data class LinkedProviderInfo(
    val providerId: String,
    val label: String,
    val maskedIdentifier: String? = null
)

/**
 * Gateway abstraction enabling deterministic JVM unit testing of linked accounts logic.
 */
interface LinkedAccountsGateway {
    fun getLinkedProviders(): List<LinkedProviderInfo>
    suspend fun unlink(providerId: String): Result<Unit>
}

private class FirebaseLinkedAccountsGateway(private val appContext: Context) : LinkedAccountsGateway {

    private fun currentUser() = runCatching {
        if (FirebaseApp.getApps(appContext).isEmpty()) return null
        FirebaseAuth.getInstance().currentUser
    }.getOrNull()

    override fun getLinkedProviders(): List<LinkedProviderInfo> {
        val user = currentUser() ?: return emptyList()
        return user.providerData
            .map { it.providerId }
            .filter { it != "firebase" && it.isNotBlank() }
            .distinct()
            .map { providerId ->
                when (providerId) {
                    "google.com" -> LinkedProviderInfo(
                        providerId = providerId,
                        label = "Google",
                        maskedIdentifier = user.email?.let { AuthDiagnostics.maskEmail(it) }
                    )
                    "password" -> LinkedProviderInfo(
                        providerId = providerId,
                        label = "Email / Password",
                        maskedIdentifier = user.email?.let { AuthDiagnostics.maskEmail(it) }
                    )
                    "phone" -> LinkedProviderInfo(
                        providerId = providerId,
                        label = "Phone (SMS)",
                        maskedIdentifier = user.phoneNumber?.let { AuthDiagnostics.maskPhone(it) }
                    )
                    else -> LinkedProviderInfo(
                        providerId = providerId,
                        label = providerId.replaceFirstChar { it.uppercase() }
                    )
                }
            }
    }

    override suspend fun unlink(providerId: String): Result<Unit> {
        val user = currentUser() ?: return Result.failure(
            IllegalStateException("Sign in first to manage linked accounts.")
        )
        return try {
            user.unlink(providerId).await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}

/**
 * Manages viewing and safely unlinking Firebase authentication providers from Settings.
 * Refuses to unlink the last remaining provider to prevent accidental account lockout.
 */
class LinkedAccountsManager private constructor(context: Context) {

    companion object {
        @Volatile
        private var instance: LinkedAccountsManager? = null

        fun getInstance(context: Context): LinkedAccountsManager {
            return instance ?: synchronized(this) {
                instance ?: LinkedAccountsManager(context.applicationContext).also { instance = it }
            }
        }

        internal fun resetForTesting() {
            synchronized(this) {
                instance = null
            }
        }
    }

    private val defaultGateway = FirebaseLinkedAccountsGateway(context)

    @Volatile
    internal var gatewayForTesting: LinkedAccountsGateway? = null

    private val gateway: LinkedAccountsGateway
        get() = gatewayForTesting ?: defaultGateway

    fun loadLinkedProviders(): List<LinkedProviderInfo> = gateway.getLinkedProviders()

    suspend fun unlinkProvider(providerId: String): Result<List<LinkedProviderInfo>> =
        withContext(AppDispatchers.io) {
            val current = gateway.getLinkedProviders()
            if (current.none { it.providerId == providerId }) {
                return@withContext Result.failure(IllegalArgumentException("That provider is not linked."))
            }
            if (current.size <= 1) {
                return@withContext Result.failure(
                    IllegalStateException("Link another sign-in method before removing your last one.")
                )
            }
            val res = gateway.unlink(providerId)
            res.fold(
                onSuccess = {
                    AuthDiagnostics.logEvent(providerId, "provider_unlinked")
                    Result.success(gateway.getLinkedProviders())
                },
                onFailure = { err ->
                    AuthDiagnostics.logWarning(providerId, "provider_unlink_failed", err::class.java.simpleName)
                    Result.failure(err)
                }
            )
        }
}
