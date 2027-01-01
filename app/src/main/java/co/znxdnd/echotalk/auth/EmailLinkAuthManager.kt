package co.znxdnd.echotalk.auth

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import co.znxdnd.echotalk.utils.AppDispatchers
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.ActionCodeSettings
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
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
 * Operation mode when completing an incoming Firebase email authentication link.
 */
enum class EmailLinkMode {
    SIGN_IN,
    LINK_ACCOUNT,
    REAUTHENTICATE
}

/**
 * Verified Firebase user snapshot returned by Email Link operations without leaking tokens.
 */
data class EmailLinkUserSnapshot(
    val uid: String,
    val email: String?,
    val emailVerified: Boolean
)

/**
 * Pending incoming link UI state emitted whenever an email link intent is opened.
 */
sealed class EmailLinkPromptState {
    data object Idle : EmailLinkPromptState()

    data class ReadyToComplete(
        val emailLink: String,
        val prefilledEmail: String,
        val isSignedInForLinkOrReauth: Boolean
    ) : EmailLinkPromptState()

    data class NeedsEmailConfirmation(
        val emailLink: String,
        val reason: String,
        val isSignedInForLinkOrReauth: Boolean
    ) : EmailLinkPromptState()
}

/**
 * Gateway abstraction enabling deterministic JVM unit testing without live Firebase calls.
 */
interface EmailLinkGateway {
    fun hasCurrentUser(): Boolean
    fun isSignInWithEmailLink(link: String): Boolean
    suspend fun sendSignInLink(
        email: String,
        continueUrl: String,
        packageName: String,
        installIfNotAvailable: Boolean,
        minimumVersion: String?,
        linkDomain: String?
    ): Result<Unit>
    suspend fun signInWithEmailLink(email: String, emailLink: String): Result<EmailLinkUserSnapshot>
    suspend fun linkWithEmailLink(email: String, emailLink: String): Result<EmailLinkUserSnapshot>
    suspend fun reauthenticateWithEmailLink(email: String, emailLink: String): Result<EmailLinkUserSnapshot>
}

private class FirebaseEmailLinkGateway(private val appContext: Context) : EmailLinkGateway {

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

    override fun hasCurrentUser(): Boolean = runCatching { authOrNull()?.currentUser != null }.getOrDefault(false)

    override fun isSignInWithEmailLink(link: String): Boolean {
        val auth = authOrNull() ?: return false
        return runCatching { auth.isSignInWithEmailLink(link) }.getOrDefault(false)
    }

    override suspend fun sendSignInLink(
        email: String,
        continueUrl: String,
        packageName: String,
        installIfNotAvailable: Boolean,
        minimumVersion: String?,
        linkDomain: String?
    ): Result<Unit> {
        val auth = authOrNull() ?: return Result.failure(
            IllegalStateException("Firebase Auth is not initialized. Check app/google-services.json.")
        )
        return try {
            val builder = ActionCodeSettings.newBuilder()
                .setUrl(continueUrl)
                .setHandleCodeInApp(true)
                .setAndroidPackageName(packageName, installIfNotAvailable, minimumVersion)
            if (!linkDomain.isNullOrBlank()) {
                builder.setLinkDomain(linkDomain)
            }
            auth.sendSignInLinkToEmail(email, builder.build()).await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            if (ce is TimeoutCancellationException) Result.failure(ce) else throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    override suspend fun signInWithEmailLink(email: String, emailLink: String): Result<EmailLinkUserSnapshot> {
        val auth = authOrNull() ?: return Result.failure(
            IllegalStateException("Firebase Auth is not initialized. Check app/google-services.json.")
        )
        return try {
            val result = auth.signInWithEmailLink(email, emailLink).await()
            val user = result.user ?: return Result.failure(
                IllegalStateException("Firebase returned no user for this sign-in link.")
            )
            Result.success(
                EmailLinkUserSnapshot(
                    uid = user.uid,
                    email = user.email,
                    emailVerified = user.isEmailVerified
                )
            )
        } catch (ce: CancellationException) {
            if (ce is TimeoutCancellationException) Result.failure(ce) else throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    override suspend fun linkWithEmailLink(email: String, emailLink: String): Result<EmailLinkUserSnapshot> {
        val user = authOrNull()?.currentUser ?: return Result.failure(
            IllegalStateException("Sign in first before linking an email address.")
        )
        return try {
            val credential = EmailAuthProvider.getCredentialWithLink(email, emailLink)
            val result = user.linkWithCredential(credential).await()
            val updated = result.user ?: user
            Result.success(
                EmailLinkUserSnapshot(
                    uid = updated.uid,
                    email = updated.email,
                    emailVerified = updated.isEmailVerified
                )
            )
        } catch (ce: CancellationException) {
            if (ce is TimeoutCancellationException) Result.failure(ce) else throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    override suspend fun reauthenticateWithEmailLink(email: String, emailLink: String): Result<EmailLinkUserSnapshot> {
        val user = authOrNull()?.currentUser ?: return Result.failure(
            IllegalStateException("Sign in first before re-authenticating.")
        )
        return try {
            val credential = EmailAuthProvider.getCredentialWithLink(email, emailLink)
            user.reauthenticate(credential).await()
            Result.success(
                EmailLinkUserSnapshot(
                    uid = user.uid,
                    email = user.email,
                    emailVerified = user.isEmailVerified
                )
            )
        } catch (ce: CancellationException) {
            if (ce is TimeoutCancellationException) Result.failure(ce) else throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}

/**
 * Coordinates passwordless Firebase Email Link sign-in, linking, and re-authentication.
 *
 * Security invariants:
 * - Never embeds the user's email inside the action link URL query string.
 * - Stores the pending email locally in app-private storage with a 1-hour TTL and wipes it
 *   immediately after completion or cancellation.
 * - Requires explicit email confirmation when opened on another device or after TTL expiry to
 *   prevent session-fixation attacks.
 * - Never logs emails, full deep-link URLs, or `oobCode` tokens.
 */
class EmailLinkAuthManager private constructor(private val context: Context) {

    companion object {
        private const val TAG = "EmailLinkAuth"
        private const val PREFS_NAME = "echotalk_email_link_auth"
        private const val KEY_PENDING_EMAIL = "pending_email"
        private const val KEY_PENDING_TIMESTAMP_MS = "pending_timestamp_ms"
        const val PENDING_EMAIL_TTL_MS = 60L * 60L * 1000L // 1 hour
        const val DEFAULT_CONTINUE_URL = "https://gen-lang-client-0040569582.firebaseapp.com/__/auth/action"
        const val PROVIDER_TIMEOUT_MS = 10_000L

        private val EMAIL_REGEX = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

        @Volatile
        private var instance: EmailLinkAuthManager? = null

        fun getInstance(context: Context): EmailLinkAuthManager {
            return instance ?: synchronized(this) {
                instance ?: EmailLinkAuthManager(context.applicationContext).also { instance = it }
            }
        }

        internal fun normalizeEmail(raw: String): String = raw.trim().lowercase(Locale.US)

        internal fun isValidEmail(raw: String): Boolean = EMAIL_REGEX.matches(normalizeEmail(raw))

        internal fun mapEmailLinkError(error: Throwable): String {
            val code = (error as? FirebaseAuthException)?.errorCode?.uppercase(Locale.US)
            return when {
                error is TimeoutCancellationException ->
                    "Request timed out. Check your connection and try again."
                error is FirebaseNetworkException || error is IOException ->
                    "Network unavailable. Check your connection and try again."
                error is FirebaseTooManyRequestsException ->
                    "Too many email link requests. Please wait a moment and try again."
                error is FirebaseAuthUserCollisionException ||
                    code == "ERROR_CREDENTIAL_ALREADY_IN_USE" ||
                    code == "ERROR_EMAIL_ALREADY_IN_USE" ->
                    "This email is already linked to another account."
                code == "ERROR_OPERATION_NOT_ALLOWED" ->
                    "Email link sign-in is disabled in Firebase Console. Enable Email/Password -> Email link (passwordless sign-in)."
                code == "ERROR_INVALID_ACTION_CODE" || code == "ERROR_EXPIRED_ACTION_CODE" ->
                    "This sign-in link has expired or was already used. Request a new link."
                code == "ERROR_USER_MISMATCH" ->
                    "This link belongs to a different account than the one currently signed in."
                code == "ERROR_INVALID_EMAIL" ->
                    "Enter a valid email address."
                code == "ERROR_UNAUTHORIZED_DOMAIN" || code == "ERROR_INVALID_CONTINUE_URI" ->
                    "The continue URL domain is not authorized in Firebase Console -> Authentication -> Settings."
                error is IllegalStateException ->
                    error.message?.takeIf { it.isNotBlank() }
                        ?: "Could not complete email link authentication. Request a new link and try again."
                else ->
                    "Could not complete email link authentication. Request a new link and try again."
            }
        }

        internal fun resetForTesting() {
            synchronized(this) {
                instance?.clearPendingEmail()
                instance = null
            }
        }
    }

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val defaultGateway = FirebaseEmailLinkGateway(context)

    @Volatile
    internal var gatewayForTesting: EmailLinkGateway? = null

    @Volatile
    internal var timeoutMsForTesting: Long = PROVIDER_TIMEOUT_MS

    private val gateway: EmailLinkGateway
        get() = gatewayForTesting ?: defaultGateway

    private val _promptState = MutableStateFlow<EmailLinkPromptState>(EmailLinkPromptState.Idle)
    val promptState: StateFlow<EmailLinkPromptState> = _promptState.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    /**
     * Validates and sends a passwordless sign-in link to [rawEmail].
     * Does not append the email address to [continueUrl] to prevent URL/log PII leakage.
     */
    suspend fun sendSignInLink(
        rawEmail: String,
        continueUrl: String = DEFAULT_CONTINUE_URL,
        linkDomain: String? = null,
        nowMs: Long = System.currentTimeMillis()
    ): Result<Unit> = withContext(AppDispatchers.io) {
        val email = normalizeEmail(rawEmail)
        if (!isValidEmail(email)) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid email address."))
        }
        val cleanContinueUrl = continueUrl.trim()
        val parsedUri = runCatching { Uri.parse(cleanContinueUrl) }.getOrNull()
        if (parsedUri == null || !cleanContinueUrl.startsWith("https://", ignoreCase = true)) {
            return@withContext Result.failure(IllegalArgumentException("Continue URL must use HTTPS."))
        }
        if (cleanContinueUrl.contains(email, ignoreCase = true)) {
            return@withContext Result.failure(
                IllegalArgumentException("For security, do not embed email addresses in the link URL.")
            )
        }
        _isBusy.value = true
        try {
            val result = withTimeout(timeoutMsForTesting) {
                gateway.sendSignInLink(
                    email = email,
                    continueUrl = cleanContinueUrl,
                    packageName = context.packageName,
                    installIfNotAvailable = true,
                    minimumVersion = null,
                    linkDomain = linkDomain?.trim()?.takeIf { it.isNotBlank() }
                )
            }
            result.fold(
                onSuccess = {
                    savePendingEmail(email, nowMs)
                    Log.i(TAG, "Email sign-in link dispatched")
                    Result.success(Unit)
                },
                onFailure = { err ->
                    val code = (err as? FirebaseAuthException)?.errorCode ?: err::class.java.simpleName
                    Log.w(TAG, "sendSignInLink failed: $code")
                    Result.failure(Exception(mapEmailLinkError(err), err))
                }
            )
        } catch (te: TimeoutCancellationException) {
            Log.w(TAG, "sendSignInLink timed out")
            Result.failure(Exception(mapEmailLinkError(te), te))
        } finally {
            _isBusy.value = false
        }
    }

    /**
     * Checks an incoming Activity [intent] for a Firebase email authentication link.
     * Returns true if the link was captured for completion/confirmation.
     */
    fun captureIncomingIntent(
        intent: Intent?,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val link = intent?.dataString?.trim().orEmpty()
        return captureIncomingLink(link, nowMs)
    }

    /**
     * Evaluates an incoming URL string against Firebase's `isSignInWithEmailLink` check.
     * Never trusts email addresses embedded in query strings.
     */
    fun captureIncomingLink(
        emailLink: String,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val cleanLink = emailLink.trim()
        if (cleanLink.isEmpty() || !gateway.isSignInWithEmailLink(cleanLink)) {
            return false
        }
        val savedEmail = readValidPendingEmail(nowMs)
        val hasCurrentUser = gateway.hasCurrentUser()
        _promptState.value = if (savedEmail != null) {
            EmailLinkPromptState.ReadyToComplete(
                emailLink = cleanLink,
                prefilledEmail = savedEmail,
                isSignedInForLinkOrReauth = hasCurrentUser
            )
        } else {
            EmailLinkPromptState.NeedsEmailConfirmation(
                emailLink = cleanLink,
                reason = "Confirm the email address that received this link before continuing.",
                isSignedInForLinkOrReauth = hasCurrentUser
            )
        }
        Log.i(TAG, "Captured incoming email link (sameDevice=${savedEmail != null})")
        return true
    }

    /**
     * Completes sign-in, linking, or re-authentication for the given [emailLink] and [rawEmail].
     */
    suspend fun completeEmailLinkAction(
        rawEmail: String,
        emailLink: String,
        mode: EmailLinkMode = EmailLinkMode.SIGN_IN
    ): Result<EmailLinkUserSnapshot> = withContext(AppDispatchers.io) {
        val email = normalizeEmail(rawEmail)
        if (!isValidEmail(email)) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid email address."))
        }
        val cleanLink = emailLink.trim()
        if (!gateway.isSignInWithEmailLink(cleanLink)) {
            return@withContext Result.failure(
                IllegalArgumentException("This link is not a valid email sign-in link.")
            )
        }
        _isBusy.value = true
        try {
            val res = withTimeout(timeoutMsForTesting) {
                when (mode) {
                    EmailLinkMode.SIGN_IN -> gateway.signInWithEmailLink(email, cleanLink)
                    EmailLinkMode.LINK_ACCOUNT -> gateway.linkWithEmailLink(email, cleanLink)
                    EmailLinkMode.REAUTHENTICATE -> gateway.reauthenticateWithEmailLink(email, cleanLink)
                }
            }
            res.fold(
                onSuccess = { user ->
                    clearPendingEmail()
                    _promptState.value = EmailLinkPromptState.Idle
                    Log.i(TAG, "Email link action completed (mode=${mode.name})")
                    Result.success(user)
                },
                onFailure = { err ->
                    val code = (err as? FirebaseAuthException)?.errorCode ?: err::class.java.simpleName
                    Log.w(TAG, "Email link action failed (mode=${mode.name}, code=$code)")
                    Result.failure(Exception(mapEmailLinkError(err), err))
                }
            )
        } catch (te: TimeoutCancellationException) {
            Log.w(TAG, "Email link action timed out (mode=${mode.name})")
            Result.failure(Exception(mapEmailLinkError(te), te))
        } finally {
            _isBusy.value = false
        }
    }

    fun dismissPrompt() {
        clearPendingEmail()
        _promptState.value = EmailLinkPromptState.Idle
    }

    internal fun savePendingEmail(email: String, timestampMs: Long) {
        prefs.edit()
            .putString(KEY_PENDING_EMAIL, normalizeEmail(email))
            .putLong(KEY_PENDING_TIMESTAMP_MS, timestampMs)
            .apply()
    }

    internal fun readValidPendingEmail(nowMs: Long = System.currentTimeMillis()): String? {
        val email = prefs.getString(KEY_PENDING_EMAIL, null)?.trim()?.takeIf { it.isNotEmpty() }
            ?: return null
        val savedAt = prefs.getLong(KEY_PENDING_TIMESTAMP_MS, 0L)
        if (savedAt <= 0L || (nowMs - savedAt) > PENDING_EMAIL_TTL_MS || nowMs < savedAt) {
            clearPendingEmail()
            return null
        }
        return email
    }

    fun clearPendingEmail() {
        prefs.edit()
            .remove(KEY_PENDING_EMAIL)
            .remove(KEY_PENDING_TIMESTAMP_MS)
            .apply()
    }
}
