package co.znxdnd.echotalk.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import co.znxdnd.echotalk.R
import co.znxdnd.echotalk.utils.AppDispatchers
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.util.Locale

/**
 * Operation mode when completing Google authentication via Jetpack Credential Manager.
 */
enum class GoogleAuthMode {
    SIGN_IN,
    LINK_ACCOUNT,
    REAUTHENTICATE
}

/**
 * Verified Firebase user snapshot returned by Google Auth operations without leaking tokens.
 */
data class GoogleAuthUserSnapshot(
    val uid: String,
    val email: String?,
    val displayName: String?
)

/**
 * UI state machine for interactive Google Sign-In, linking, and re-authentication.
 */
sealed class GoogleAuthState {
    data object Idle : GoogleAuthState()
    data class Authenticating(val mode: GoogleAuthMode) : GoogleAuthState()
    data class Authenticated(
        val user: GoogleAuthUserSnapshot,
        val mode: GoogleAuthMode
    ) : GoogleAuthState()
    data class Error(
        val message: String,
        val isCancelled: Boolean = false
    ) : GoogleAuthState()
}

/**
 * Gateway abstraction enabling deterministic JVM unit testing without live Credential Manager / Play Services.
 */
interface GoogleAuthGateway {
    fun hasCurrentUser(): Boolean
    suspend fun requestGoogleIdToken(activity: Activity): Result<String>
    suspend fun signInWithIdToken(idToken: String): Result<GoogleAuthUserSnapshot>
    suspend fun linkWithIdToken(idToken: String): Result<GoogleAuthUserSnapshot>
    suspend fun reauthenticateWithIdToken(idToken: String): Result<GoogleAuthUserSnapshot>
}

private tailrec fun Context.googleFindActivityOrNull(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.googleFindActivityOrNull()
    else -> null
}

private class CredentialManagerGoogleAuthGateway(private val appContext: Context) : GoogleAuthGateway {

    private fun authOrNull(): FirebaseAuth? {
        return try {
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                runCatching { FirebaseApp.initializeApp(appContext) }
            }
            if (FirebaseApp.getApps(appContext).isNotEmpty()) {
                FirebaseAuth.getInstance()
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    override fun hasCurrentUser(): Boolean =
        runCatching { authOrNull()?.currentUser != null }.getOrDefault(false)

    override suspend fun requestGoogleIdToken(activity: Activity): Result<String> {
        val webClientId = runCatching {
            appContext.getString(R.string.default_web_client_id).trim()
        }.getOrDefault("")
        if (webClientId.isBlank()) {
            return Result.failure(
                IllegalStateException("Google Sign-In is not configured. Check app/google-services.json.")
            )
        }

        // Exactly ONE credential option per GetCredentialRequest keeps the API 36 bottom sheet responsive.
        val googleOption = GetSignInWithGoogleOption.Builder(webClientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleOption)
            .build()

        return try {
            val credentialManager = CredentialManager.create(activity)
            val response = credentialManager.getCredential(
                context = activity,
                request = request
            )
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val token = googleIdTokenCredential.idToken
                if (token.isBlank()) {
                    Result.failure(IllegalStateException("Google returned an empty ID token."))
                } else {
                    Result.success(token)
                }
            } else {
                Result.failure(IllegalStateException("Unexpected credential type returned by Google."))
            }
        } catch (cancelled: GetCredentialCancellationException) {
            AuthDiagnostics.logWarning("google", "credential_cancelled")
            Result.failure(cancelled)
        } catch (noCred: NoCredentialException) {
            AuthDiagnostics.logWarning("google", "no_credential")
            Result.failure(noCred)
        } catch (parseErr: GoogleIdTokenParsingException) {
            AuthDiagnostics.logWarning("google", "token_parse_failed")
            Result.failure(parseErr)
        } catch (ce: CancellationException) {
            throw ce
        } catch (credErr: GetCredentialException) {
            AuthDiagnostics.logWarning("google", "credential_error", credErr::class.java.simpleName)
            Result.failure(credErr)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    override suspend fun signInWithIdToken(idToken: String): Result<GoogleAuthUserSnapshot> =
        applyCredential(idToken, GoogleAuthMode.SIGN_IN)

    override suspend fun linkWithIdToken(idToken: String): Result<GoogleAuthUserSnapshot> =
        applyCredential(idToken, GoogleAuthMode.LINK_ACCOUNT)

    override suspend fun reauthenticateWithIdToken(idToken: String): Result<GoogleAuthUserSnapshot> =
        applyCredential(idToken, GoogleAuthMode.REAUTHENTICATE)

    private suspend fun applyCredential(
        idToken: String,
        mode: GoogleAuthMode
    ): Result<GoogleAuthUserSnapshot> {
        val auth = authOrNull() ?: return Result.failure(
            IllegalStateException("Firebase Auth is not initialized. Check app/google-services.json.")
        )
        return try {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            when (mode) {
                GoogleAuthMode.SIGN_IN -> {
                    val result = auth.signInWithCredential(credential).await()
                    val user = result.user ?: return Result.failure(
                        IllegalStateException("Firebase returned no user for Google Sign-In.")
                    )
                    Result.success(GoogleAuthUserSnapshot(user.uid, user.email, user.displayName))
                }
                GoogleAuthMode.LINK_ACCOUNT -> {
                    val current = auth.currentUser ?: return Result.failure(
                        IllegalStateException("Sign in first before linking a Google account.")
                    )
                    val result = current.linkWithCredential(credential).await()
                    val updated = result.user ?: current
                    Result.success(GoogleAuthUserSnapshot(updated.uid, updated.email, updated.displayName))
                }
                GoogleAuthMode.REAUTHENTICATE -> {
                    val current = auth.currentUser ?: return Result.failure(
                        IllegalStateException("Sign in first before re-authenticating.")
                    )
                    current.reauthenticate(credential).await()
                    Result.success(GoogleAuthUserSnapshot(current.uid, current.email, current.displayName))
                }
            }
        } catch (ce: CancellationException) {
            if (ce is TimeoutCancellationException) Result.failure(ce) else throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}

/**
 * Coordinates interactive Google Sign-In, linking, and re-authentication via Jetpack
 * Credential Manager (`GetSignInWithGoogleOption`) and Firebase Auth.
 *
 * Security invariants:
 * - Resolves the Web Client ID exclusively from `R.string.default_web_client_id`.
 * - Sends exactly one credential option per `GetCredentialRequest`.
 * - Unwraps `ContextWrapper` safely and catches `GetCredentialCancellationException` separately.
 * - Never logs Google ID tokens, emails, or account identifiers.
 */
class GoogleAuthManager private constructor(context: Context) {

    companion object {
        const val PROVIDER_TIMEOUT_MS = 15_000L

        @Volatile
        private var instance: GoogleAuthManager? = null

        fun getInstance(context: Context): GoogleAuthManager {
            return instance ?: synchronized(this) {
                instance ?: GoogleAuthManager(context.applicationContext).also { instance = it }
            }
        }

        internal fun mapGoogleAuthError(error: Throwable): String {
            val code = (error as? FirebaseAuthException)?.errorCode?.uppercase(Locale.US)
            val raw = error.message.orEmpty()
            return when {
                error is GetCredentialCancellationException ->
                    "Google sign-in was cancelled. Select an account to continue."
                error is GetCredentialInterruptedException ->
                    "Google sign-in was interrupted. Please tap Try Again."
                error is GetCredentialUnsupportedException ||
                    error is GetCredentialProviderConfigurationException ->
                    "Google Play Services needs an update to use Google Sign-In on this device."
                error is NoCredentialException ->
                    "No Google account was found on this device. Add one in Android Settings and try again."
                error is TimeoutCancellationException ->
                    "Request timed out. Check your connection and try again."
                error is FirebaseNetworkException || error is IOException ->
                    "Network unavailable. Check your connection and try again."
                error is FirebaseTooManyRequestsException ->
                    "Too many Google sign-in attempts. Please wait a moment and try again."
                error is FirebaseAuthUserCollisionException ||
                    code == "ERROR_CREDENTIAL_ALREADY_IN_USE" ->
                    "This Google account is already linked to another EchoTalk account."
                code == "ERROR_PROVIDER_ALREADY_LINKED" ->
                    "A Google account is already linked to this profile."
                code == "ERROR_USER_MISMATCH" ->
                    "The selected Google account does not match the currently signed-in account."
                code == "ERROR_OPERATION_NOT_ALLOWED" ->
                    "Google Sign-In is disabled in Firebase Console. Enable Authentication -> Sign-in method -> Google."
                raw.contains("DEVELOPER_ERROR", ignoreCase = true) ||
                    raw.contains("28444") ||
                    raw.contains("[10]") ||
                    raw.contains("statusCode=10", ignoreCase = true) ->
                    "Google Sign-In is misconfigured for this build. Confirm your SHA-1/SHA-256 fingerprints are registered in Firebase Console."
                error is IllegalStateException ->
                    error.message?.takeIf { it.isNotBlank() }
                        ?: "Could not complete Google authentication. Confirm your SHA-1/SHA-256 fingerprints are registered in Firebase Console."
                else ->
                    "Could not complete Google authentication. Confirm your SHA-1/SHA-256 fingerprints are registered in Firebase Console."
            }
        }

        internal fun resetForTesting() {
            synchronized(this) {
                instance?.reset()
                instance = null
            }
        }
    }

    private val defaultGateway = CredentialManagerGoogleAuthGateway(context)

    @Volatile
    internal var gatewayForTesting: GoogleAuthGateway? = null

    @Volatile
    internal var timeoutMsForTesting: Long = PROVIDER_TIMEOUT_MS

    private val gateway: GoogleAuthGateway
        get() = gatewayForTesting ?: defaultGateway

    private val _state = MutableStateFlow<GoogleAuthState>(GoogleAuthState.Idle)
    val state: StateFlow<GoogleAuthState> = _state.asStateFlow()

    fun hasCurrentUser(): Boolean = gateway.hasCurrentUser()

    /**
     * Launches interactive Google Credential Manager sign-in, account linking, or re-authentication.
     */
    suspend fun authenticate(
        context: Context,
        mode: GoogleAuthMode = GoogleAuthMode.SIGN_IN
    ): Result<GoogleAuthUserSnapshot> {
        val activity = context.googleFindActivityOrNull()
            ?: run {
                val msg = "Unable to open Google Sign-In from this context."
                _state.value = GoogleAuthState.Error(message = msg)
                return Result.failure(IllegalStateException(msg))
            }

        _state.value = GoogleAuthState.Authenticating(mode)

        // Credential Manager must run from Activity context; Firebase credential exchange runs on IO.
        val tokenResult = try {
            gateway.requestGoogleIdToken(activity)
        } catch (ce: CancellationException) {
            _state.value = GoogleAuthState.Idle
            throw ce
        }

        val idToken = tokenResult.getOrElse { err ->
            val isCancelled = err is GetCredentialCancellationException
            val msg = mapGoogleAuthError(err)
            _state.value = GoogleAuthState.Error(message = msg, isCancelled = isCancelled)
            return Result.failure(Exception(msg, err))
        }

        return withContext(AppDispatchers.io) {
            try {
                val res = withTimeout(timeoutMsForTesting) {
                    when (mode) {
                        GoogleAuthMode.SIGN_IN -> gateway.signInWithIdToken(idToken)
                        GoogleAuthMode.LINK_ACCOUNT -> gateway.linkWithIdToken(idToken)
                        GoogleAuthMode.REAUTHENTICATE -> gateway.reauthenticateWithIdToken(idToken)
                    }
                }
                res.fold(
                    onSuccess = { snapshot ->
                        _state.value = GoogleAuthState.Authenticated(user = snapshot, mode = mode)
                        AuthDiagnostics.logEvent("google", "action_success_${mode.name.lowercase(Locale.US)}")
                        Result.success(snapshot)
                    },
                    onFailure = { err ->
                        val errCode = (err as? FirebaseAuthException)?.errorCode ?: err::class.java.simpleName
                        val mapped = mapGoogleAuthError(err)
                        AuthDiagnostics.logWarning("google", "action_failed_${mode.name.lowercase(Locale.US)}", errCode)
                        _state.value = GoogleAuthState.Error(message = mapped)
                        Result.failure(Exception(mapped, err))
                    }
                )
            } catch (te: TimeoutCancellationException) {
                val mapped = mapGoogleAuthError(te)
                AuthDiagnostics.logWarning("google", "action_timeout_${mode.name.lowercase(Locale.US)}")
                _state.value = GoogleAuthState.Error(message = mapped)
                Result.failure(Exception(mapped, te))
            }
        }
    }

    fun reset() {
        _state.value = GoogleAuthState.Idle
    }
}
