package co.znxdnd.echotalk.auth

import android.app.Activity
import android.content.Context
import co.znxdnd.echotalk.BuildConfig
import co.znxdnd.echotalk.data.remote.SupabaseAuthService
import co.znxdnd.echotalk.data.remote.SupabaseAuthUser
import co.znxdnd.echotalk.data.remote.SupabaseConfig
import co.znxdnd.echotalk.data.remote.SupabaseSocialRepository
import co.znxdnd.echotalk.data.remote.SyncAccountException
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseOptions
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import io.github.jan.supabase.exceptions.RestException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await
import java.io.IOException

enum class ProviderFailureKind {
    INVALID_CREDENTIALS,
    EMAIL_ALREADY_IN_USE,
    UNREACHABLE,
    RATE_LIMITED,
    ACCOUNT_UNAVAILABLE,
    WEAK_PASSWORD,
    EMAIL_DELIVERY,
    REAUTH_REQUIRED,
    OTHER
}

data class FirebaseUserRecord(
    val uid: String,
    val email: String?,
    val displayName: String?,
    val emailVerified: Boolean,
    val providerIds: List<String> = emptyList(),
    val rawUser: FirebaseUser? = null
)

sealed class ProviderResult<out T> {
    data class Success<T>(val value: T) : ProviderResult<T>()
    data class Failure(
        val kind: ProviderFailureKind,
        val code: String,
        val error: Throwable,
        val retryAfterSeconds: Long = 60L
    ) : ProviderResult<Nothing>()
}

class ProvidersUnreachableException(
    message: String = AuthConstants.PROVIDERS_UNREACHABLE_MESSAGE,
    cause: Throwable? = null
) : Exception(message, cause)

class CheckEmailRequiredException(
    val email: String,
    message: String = AuthConstants.CHECK_EMAIL_VERIFICATION_MESSAGE
) : Exception(message)

class AuthInFlightException(
    message: String = "Authentication request already in progress."
) : Exception(message)

interface AuthBackendBridge {
    fun currentFirebaseUser(): FirebaseUserRecord?
    fun currentSupabaseUser(): SupabaseAuthUser?
    fun isSupabaseConfigured(): Boolean
    fun isSupabaseGoogleSession(): Boolean
    suspend fun restoreSupabaseSession(): SupabaseAuthUser?

    suspend fun firebaseCreateUser(email: String, password: String): ProviderResult<FirebaseUserRecord>
    suspend fun firebaseSendEmailVerification(): ProviderResult<Unit>
    suspend fun firebaseReloadCurrentUser(): ProviderResult<FirebaseUserRecord?>
    suspend fun firebaseSignInWithEmail(email: String, password: String): ProviderResult<FirebaseUserRecord>
    suspend fun firebaseSignInWithGoogleIdToken(idToken: String): ProviderResult<FirebaseUserRecord>
    suspend fun firebaseSendPasswordResetEmail(email: String): ProviderResult<Unit>
    suspend fun firebaseReauthenticate(email: String, password: String): ProviderResult<Unit>
    suspend fun firebaseUpdatePassword(email: String?, currentPassword: String?, newPassword: String): ProviderResult<Unit>
    suspend fun firebaseUpdateDisplayName(displayName: String): ProviderResult<Unit>
    suspend fun firebaseSignOut()
    suspend fun firebaseDeleteCurrentUser(email: String?, password: String?): ProviderResult<Unit>

    suspend fun supabaseSignUpWithEmail(email: String, password: String, displayName: String): ProviderResult<SupabaseAuthUser>
    suspend fun supabaseSignInWithEmail(email: String, password: String): ProviderResult<SupabaseAuthUser>
    suspend fun supabaseSignInWithUsername(username: String, password: String): ProviderResult<SupabaseAuthUser>
    suspend fun supabaseVerifyEmailCode(email: String, code: String): ProviderResult<SupabaseAuthUser>
    suspend fun supabaseResendEmailCode(email: String): ProviderResult<Unit>
    suspend fun supabaseSyncAccountFromFirebase(email: String, password: String): ProviderResult<Unit>
    suspend fun supabaseSignInWithGoogleIdToken(
        idToken: String,
        fallbackEmail: String?,
        fallbackName: String?,
        rawNonce: String?
    ): ProviderResult<SupabaseAuthUser>
    suspend fun supabaseSendPasswordResetForIdentifier(identifier: String): ProviderResult<Unit>
    suspend fun supabaseReauthenticate(password: String): ProviderResult<Unit>
    suspend fun supabaseUpdatePassword(newPassword: String): ProviderResult<Unit>
    suspend fun supabaseUpdateEmail(newEmail: String): ProviderResult<Unit>
    suspend fun supabaseResendEmailChange(newEmail: String): ProviderResult<Unit>
    suspend fun supabaseSignOut()
    suspend fun supabaseDeleteAccountOnServer(): ProviderResult<Unit>
    suspend fun checkAndReactivateAccount(): Result<Boolean>
}

internal class DefaultAuthBackendBridge(context: Context) : AuthBackendBridge {

    private val appContext = context.applicationContext
    private val supabaseAuth = SupabaseAuthService.getInstance(appContext)
    private val socialRepo = SupabaseSocialRepository.getInstance()

    private val firebaseAuth: FirebaseAuth? by lazy {
        initFirebaseAuthSafely(appContext)
    }

    private fun initFirebaseAuthSafely(ctx: Context): FirebaseAuth? {
        return try {
            if (FirebaseApp.getApps(ctx).isEmpty()) {
                runCatching { FirebaseApp.initializeApp(ctx) }
            }
            if (FirebaseApp.getApps(ctx).isEmpty()) {
                val placeholder = FirebaseOptions.Builder()
                    .setApplicationId("1:000000000000:android:echotalk_fallback")
                    .setApiKey("AIzaPlaceholderFallbackKeyForOfflineAuth")
                    .setProjectId("echotalk-fallback")
                    .build()
                runCatching { FirebaseApp.initializeApp(ctx, placeholder) }
            }
            if (FirebaseApp.getApps(ctx).isNotEmpty()) {
                FirebaseAuth.getInstance()
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun FirebaseUser.toRecord(): FirebaseUserRecord = FirebaseUserRecord(
        uid = uid,
        email = email,
        displayName = displayName,
        emailVerified = isEmailVerified,
        providerIds = providerData.map { it.providerId },
        rawUser = this
    )

    override fun currentFirebaseUser(): FirebaseUserRecord? =
        runCatching { firebaseAuth?.currentUser?.toRecord() }.getOrNull()

    override fun currentSupabaseUser(): SupabaseAuthUser? =
        supabaseAuth.currentUser.value ?: supabaseAuth.getCurrentUserIdOrNull()?.let { id ->
            SupabaseAuthUser(id = id, email = null, displayName = null)
        }

    override fun isSupabaseConfigured(): Boolean = SupabaseConfig.isConfigured

    override fun isSupabaseGoogleSession(): Boolean = supabaseAuth.isGoogleProviderSession()

    override suspend fun restoreSupabaseSession(): SupabaseAuthUser? {
        return if (SupabaseConfig.isConfigured) supabaseAuth.restoreSession() else null
    }

    override suspend fun firebaseCreateUser(email: String, password: String): ProviderResult<FirebaseUserRecord> {
        val auth = firebaseAuth ?: return ProviderResult.Failure(
            kind = ProviderFailureKind.UNREACHABLE,
            code = "firebase_not_initialized",
            error = IllegalStateException("FirebaseAuth unavailable")
        )
        return try {
            val res = auth.createUserWithEmailAndPassword(email, password).await()
            val user = res.user ?: auth.currentUser
                ?: return ProviderResult.Failure(
                    kind = ProviderFailureKind.OTHER,
                    code = "firebase_null_user",
                    error = IllegalStateException("Firebase returned null user")
                )
            ProviderResult.Success(user.toRecord())
        } catch (ce: CancellationException) {
            if (ce is TimeoutCancellationException) {
                ProviderResult.Failure(ProviderFailureKind.UNREACHABLE, "timeout", ce)
            } else {
                throw ce
            }
        } catch (t: Throwable) {
            classifyFirebaseFailure(t)
        }
    }

    override suspend fun firebaseSendEmailVerification(): ProviderResult<Unit> {
        val user = firebaseAuth?.currentUser ?: return ProviderResult.Failure(
            kind = ProviderFailureKind.OTHER,
            code = "firebase_no_current_user",
            error = IllegalStateException("No Firebase user")
        )
        return try {
            user.sendEmailVerification().await()
            ProviderResult.Success(Unit)
        } catch (ce: CancellationException) {
            if (ce is TimeoutCancellationException) {
                ProviderResult.Failure(ProviderFailureKind.UNREACHABLE, "timeout", ce)
            } else {
                throw ce
            }
        } catch (t: Throwable) {
            classifyFirebaseFailure(t)
        }
    }

    override suspend fun firebaseReloadCurrentUser(): ProviderResult<FirebaseUserRecord?> {
        val user = firebaseAuth?.currentUser ?: return ProviderResult.Success(null)
        return try {
            user.reload().await()
            ProviderResult.Success(firebaseAuth?.currentUser?.toRecord())
        } catch (ce: CancellationException) {
            if (ce is TimeoutCancellationException) {
                ProviderResult.Failure(ProviderFailureKind.UNREACHABLE, "timeout", ce)
            } else {
                throw ce
            }
        } catch (t: Throwable) {
            classifyFirebaseFailure(t)
        }
    }

    override suspend fun firebaseSignInWithEmail(email: String, password: String): ProviderResult<FirebaseUserRecord> {
        val auth = firebaseAuth ?: return ProviderResult.Failure(
            kind = ProviderFailureKind.UNREACHABLE,
            code = "firebase_not_initialized",
            error = IllegalStateException("FirebaseAuth unavailable")
        )
        return try {
            val res = auth.signInWithEmailAndPassword(email, password).await()
            val user = res.user ?: auth.currentUser
                ?: return ProviderResult.Failure(
                    kind = ProviderFailureKind.OTHER,
                    code = "firebase_null_user",
                    error = IllegalStateException("Firebase returned null user")
                )
            ProviderResult.Success(user.toRecord())
        } catch (ce: CancellationException) {
            if (ce is TimeoutCancellationException) {
                ProviderResult.Failure(ProviderFailureKind.UNREACHABLE, "timeout", ce)
            } else {
                throw ce
            }
        } catch (t: Throwable) {
            classifyFirebaseFailure(t)
        }
    }

    override suspend fun firebaseSignInWithGoogleIdToken(idToken: String): ProviderResult<FirebaseUserRecord> {
        val auth = firebaseAuth ?: return ProviderResult.Failure(
            kind = ProviderFailureKind.UNREACHABLE,
            code = "firebase_not_initialized",
            error = IllegalStateException("FirebaseAuth unavailable")
        )
        return try {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val res = auth.signInWithCredential(credential).await()
            val user = res.user ?: auth.currentUser
                ?: return ProviderResult.Failure(
                    kind = ProviderFailureKind.OTHER,
                    code = "firebase_null_user",
                    error = IllegalStateException("Firebase returned null user")
                )
            ProviderResult.Success(user.toRecord())
        } catch (ce: CancellationException) {
            if (ce is TimeoutCancellationException) {
                ProviderResult.Failure(ProviderFailureKind.UNREACHABLE, "timeout", ce)
            } else {
                throw ce
            }
        } catch (t: Throwable) {
            classifyFirebaseFailure(t)
        }
    }

    override suspend fun firebaseSendPasswordResetEmail(email: String): ProviderResult<Unit> {
        val auth = firebaseAuth ?: return ProviderResult.Failure(
            kind = ProviderFailureKind.UNREACHABLE,
            code = "firebase_not_initialized",
            error = IllegalStateException("FirebaseAuth unavailable")
        )
        return try {
            auth.sendPasswordResetEmail(email).await()
            ProviderResult.Success(Unit)
        } catch (ce: CancellationException) {
            if (ce is TimeoutCancellationException) {
                ProviderResult.Failure(ProviderFailureKind.UNREACHABLE, "timeout", ce)
            } else {
                throw ce
            }
        } catch (t: Throwable) {
            classifyFirebaseFailure(t)
        }
    }

    override suspend fun firebaseReauthenticate(email: String, password: String): ProviderResult<Unit> {
        val user = firebaseAuth?.currentUser ?: return ProviderResult.Failure(
            kind = ProviderFailureKind.REAUTH_REQUIRED,
            code = "firebase_no_current_user",
            error = IllegalStateException("No Firebase user")
        )
        return try {
            user.reauthenticate(EmailAuthProvider.getCredential(email, password)).await()
            ProviderResult.Success(Unit)
        } catch (ce: CancellationException) {
            if (ce is TimeoutCancellationException) {
                ProviderResult.Failure(ProviderFailureKind.UNREACHABLE, "timeout", ce)
            } else {
                throw ce
            }
        } catch (t: Throwable) {
            classifyFirebaseFailure(t)
        }
    }

    override suspend fun firebaseUpdatePassword(
        email: String?,
        currentPassword: String?,
        newPassword: String
    ): ProviderResult<Unit> {
        val auth = firebaseAuth ?: return ProviderResult.Failure(
            kind = ProviderFailureKind.UNREACHABLE,
            code = "firebase_not_initialized",
            error = IllegalStateException("FirebaseAuth unavailable")
        )
        return try {
            var user = auth.currentUser
            if (user == null && !email.isNullOrBlank() && !currentPassword.isNullOrBlank()) {
                val signInRes = firebaseSignInWithEmail(email, currentPassword)
                user = (signInRes as? ProviderResult.Success)?.value?.rawUser ?: auth.currentUser
            }
            if (user == null && !email.isNullOrBlank()) {
                val createRes = firebaseCreateUser(email, newPassword)
                return when (createRes) {
                    is ProviderResult.Success -> ProviderResult.Success(Unit)
                    is ProviderResult.Failure -> createRes
                }
            }
            if (user == null) {
                return ProviderResult.Failure(
                    kind = ProviderFailureKind.REAUTH_REQUIRED,
                    code = "firebase_no_current_user",
                    error = IllegalStateException("No Firebase user")
                )
            }
            if (!email.isNullOrBlank() && !currentPassword.isNullOrBlank()) {
                runCatching {
                    user.reauthenticate(EmailAuthProvider.getCredential(email, currentPassword)).await()
                }
            }
            user.updatePassword(newPassword).await()
            ProviderResult.Success(Unit)
        } catch (ce: CancellationException) {
            if (ce is TimeoutCancellationException) {
                ProviderResult.Failure(ProviderFailureKind.UNREACHABLE, "timeout", ce)
            } else {
                throw ce
            }
        } catch (t: Throwable) {
            classifyFirebaseFailure(t)
        }
    }

    override suspend fun firebaseUpdateDisplayName(displayName: String): ProviderResult<Unit> {
        val user = firebaseAuth?.currentUser ?: return ProviderResult.Success(Unit)
        return try {
            val req = UserProfileChangeRequest.Builder().setDisplayName(displayName).build()
            user.updateProfile(req).await()
            ProviderResult.Success(Unit)
        } catch (ce: CancellationException) {
            if (ce is TimeoutCancellationException) {
                ProviderResult.Failure(ProviderFailureKind.UNREACHABLE, "timeout", ce)
            } else {
                throw ce
            }
        } catch (t: Throwable) {
            classifyFirebaseFailure(t)
        }
    }

    override suspend fun firebaseSignOut() {
        runCatching { firebaseAuth?.signOut() }
    }

    override suspend fun firebaseDeleteCurrentUser(email: String?, password: String?): ProviderResult<Unit> {
        val auth = firebaseAuth ?: return ProviderResult.Success(Unit)
        var user = auth.currentUser
        if (user == null && !email.isNullOrBlank() && !password.isNullOrBlank()) {
            runCatching { auth.signInWithEmailAndPassword(email, password).await() }
            user = auth.currentUser
        }
        if (user == null) return ProviderResult.Success(Unit)
        return try {
            if (!email.isNullOrBlank() && !password.isNullOrBlank()) {
                runCatching {
                    user.reauthenticate(EmailAuthProvider.getCredential(email, password)).await()
                }
            }
            user.delete().await()
            ProviderResult.Success(Unit)
        } catch (ce: CancellationException) {
            if (ce is TimeoutCancellationException) {
                ProviderResult.Failure(ProviderFailureKind.UNREACHABLE, "timeout", ce)
            } else {
                throw ce
            }
        } catch (t: Throwable) {
            classifyFirebaseFailure(t)
        }
    }

    override suspend fun supabaseSignUpWithEmail(
        email: String,
        password: String,
        displayName: String
    ): ProviderResult<SupabaseAuthUser> = wrapSupabaseResult {
        supabaseAuth.signUpWithEmail(email, password, displayName)
    }

    override suspend fun supabaseSignInWithEmail(
        email: String,
        password: String
    ): ProviderResult<SupabaseAuthUser> = wrapSupabaseResult {
        supabaseAuth.signInWithEmail(email, password)
    }

    override suspend fun supabaseSignInWithUsername(
        username: String,
        password: String
    ): ProviderResult<SupabaseAuthUser> = wrapSupabaseResult {
        supabaseAuth.signInWithUsername(username, password)
    }

    override suspend fun supabaseVerifyEmailCode(
        email: String,
        code: String
    ): ProviderResult<SupabaseAuthUser> = wrapSupabaseResult {
        supabaseAuth.verifyEmailCode(email, code)
    }

    override suspend fun supabaseResendEmailCode(email: String): ProviderResult<Unit> = wrapSupabaseResult {
        supabaseAuth.resendEmailCode(email)
    }

    override suspend fun supabaseSyncAccountFromFirebase(
        email: String,
        password: String
    ): ProviderResult<Unit> = wrapSupabaseResult {
        supabaseAuth.syncAccountFromFirebase(email, password)
    }

    override suspend fun supabaseSignInWithGoogleIdToken(
        idToken: String,
        fallbackEmail: String?,
        fallbackName: String?,
        rawNonce: String?
    ): ProviderResult<SupabaseAuthUser> = wrapSupabaseResult {
        supabaseAuth.signInWithGoogleIdToken(idToken, fallbackEmail, fallbackName, rawNonce)
    }

    override suspend fun supabaseSendPasswordResetForIdentifier(identifier: String): ProviderResult<Unit> =
        wrapSupabaseResult {
            supabaseAuth.sendPasswordResetForIdentifier(identifier)
        }

    override suspend fun supabaseReauthenticate(password: String): ProviderResult<Unit> = wrapSupabaseResult {
        supabaseAuth.reauthenticateWithPassword(password)
    }

    override suspend fun supabaseUpdatePassword(newPassword: String): ProviderResult<Unit> = wrapSupabaseResult {
        supabaseAuth.updatePassword(newPassword)
    }

    override suspend fun supabaseUpdateEmail(newEmail: String): ProviderResult<Unit> = wrapSupabaseResult {
        supabaseAuth.updateEmail(newEmail)
    }

    override suspend fun supabaseResendEmailChange(newEmail: String): ProviderResult<Unit> = wrapSupabaseResult {
        supabaseAuth.resendEmailChange(newEmail)
    }

    override suspend fun supabaseSignOut() {
        runCatching { supabaseAuth.signOut() }
    }

    override suspend fun supabaseDeleteAccountOnServer(): ProviderResult<Unit> = wrapSupabaseResult {
        socialRepo.deleteAccountOnServer()
    }

    override suspend fun checkAndReactivateAccount(): Result<Boolean> {
        if (!SupabaseConfig.isConfigured) return Result.success(false)
        val stateCheck = socialRepo.checkMyAccountState().getOrNull()
        if (stateCheck == "disabled_under_review" || stateCheck == "permanently_blocked") {
            return Result.success(false)
        }
        return socialRepo.reactivateOwnProfileIfDeactivated()
    }

    private suspend inline fun <T> wrapSupabaseResult(
        crossinline block: suspend () -> Result<T>
    ): ProviderResult<T> {
        return try {
            val res = block()
            res.fold(
                onSuccess = { ProviderResult.Success(it) },
                onFailure = { classifySupabaseFailure(it) }
            )
        } catch (ce: CancellationException) {
            if (ce is TimeoutCancellationException) {
                ProviderResult.Failure(ProviderFailureKind.UNREACHABLE, "timeout", ce)
            } else {
                throw ce
            }
        } catch (t: Throwable) {
            classifySupabaseFailure(t)
        }
    }

    internal fun classifyFirebaseFailure(t: Throwable): ProviderResult.Failure {
        val code = (t as? FirebaseAuthException)?.errorCode?.lowercase()
        val msg = t.message.orEmpty()
        return when {
            t is TimeoutCancellationException ->
                ProviderResult.Failure(ProviderFailureKind.UNREACHABLE, "timeout", t)
            t is FirebaseNetworkException || isIOOrNetworkThrowable(t) ->
                ProviderResult.Failure(ProviderFailureKind.UNREACHABLE, "network_error", t)
            t is FirebaseTooManyRequestsException ->
                ProviderResult.Failure(ProviderFailureKind.RATE_LIMITED, code ?: "too_many_requests", t, 60L)
            t is FirebaseAuthUserCollisionException ||
                code == "error_email_already_in_use" ||
                msg.contains("already in use", ignoreCase = true) ->
                ProviderResult.Failure(ProviderFailureKind.EMAIL_ALREADY_IN_USE, code ?: "email_already_in_use", t)
            t is FirebaseAuthWeakPasswordException ||
                code == "error_weak_password" ->
                ProviderResult.Failure(ProviderFailureKind.WEAK_PASSWORD, code ?: "weak_password", t)
            t is FirebaseAuthRecentLoginRequiredException ||
                code == "error_requires_recent_login" ->
                ProviderResult.Failure(ProviderFailureKind.REAUTH_REQUIRED, code ?: "requires_recent_login", t)
            t is FirebaseAuthInvalidCredentialsException ||
                t is FirebaseAuthInvalidUserException ||
                code == "error_wrong_password" ||
                code == "error_user_not_found" ||
                code == "error_invalid_credential" ||
                msg.contains("INVALID_LOGIN_CREDENTIALS", ignoreCase = true) -> {
                if (code == "error_user_disabled") {
                    ProviderResult.Failure(ProviderFailureKind.ACCOUNT_UNAVAILABLE, code, t)
                } else {
                    ProviderResult.Failure(ProviderFailureKind.INVALID_CREDENTIALS, code ?: "invalid_credentials", t)
                }
            }
            msg.contains("not initialized", ignoreCase = true) ||
                msg.contains("unavailable", ignoreCase = true) ||
                msg.contains("internal error", ignoreCase = true) ->
                ProviderResult.Failure(ProviderFailureKind.UNREACHABLE, code ?: "firebase_unavailable", t)
            else ->
                ProviderResult.Failure(ProviderFailureKind.OTHER, code ?: "firebase_error", t)
        }
    }

    internal fun classifySupabaseFailure(t: Throwable): ProviderResult.Failure {
        val raw = t.message.orEmpty()
        val syncErr = t as? SyncAccountException
        val restErr = (t as? RestException) ?: (t.cause as? RestException)
        val rateLimit = findRateLimit(t)
        return when {
            t is TimeoutCancellationException ->
                ProviderResult.Failure(ProviderFailureKind.UNREACHABLE, "timeout", t)
            rateLimit != null ->
                ProviderResult.Failure(
                    ProviderFailureKind.RATE_LIMITED,
                    "rate_limited",
                    rateLimit,
                    rateLimit.retryAfterSeconds
                )
            t is SecurityException || raw == AuthConstants.ACCOUNT_UNAVAILABLE_MESSAGE ->
                ProviderResult.Failure(ProviderFailureKind.ACCOUNT_UNAVAILABLE, "account_unavailable", t)
            syncErr != null -> {
                val kind = when {
                    syncErr.isReachabilityFailure -> ProviderFailureKind.UNREACHABLE
                    syncErr.code == "firebase_invalid_credentials" -> ProviderFailureKind.INVALID_CREDENTIALS
                    else -> ProviderFailureKind.OTHER
                }
                ProviderResult.Failure(kind, syncErr.code, syncErr)
            }
            supabaseAuth.isReachabilityThrowable(t) ||
                raw == AuthConstants.OFFLINE_ERROR_MESSAGE ||
                isIOOrNetworkThrowable(t) ->
                ProviderResult.Failure(
                    ProviderFailureKind.UNREACHABLE,
                    restErr?.let { "http_${it.statusCode}" } ?: "network_error",
                    t
                )
            raw == AuthConstants.EMAIL_DELIVERY_ERROR_MESSAGE ||
                EmailDeliveryErrorClassifier.isEmailDeliveryFailure(raw, restErr?.statusCode) ->
                ProviderResult.Failure(ProviderFailureKind.EMAIL_DELIVERY, "email_delivery_failed", t)
            raw.contains("already registered", ignoreCase = true) ||
                raw.contains("already exists", ignoreCase = true) ->
                ProviderResult.Failure(ProviderFailureKind.EMAIL_ALREADY_IN_USE, "email_already_in_use", t)
            raw == AuthConstants.GENERIC_INVALID_CREDENTIALS ||
                raw == AuthConstants.WRONG_EMAIL_OR_PASSWORD ||
                raw.contains("Invalid login credentials", ignoreCase = true) ||
                raw.contains("invalid_credentials", ignoreCase = true) ||
                raw.contains("Email not confirmed", ignoreCase = true) ||
                restErr?.statusCode == 400 ||
                restErr?.statusCode == 401 ->
                ProviderResult.Failure(ProviderFailureKind.INVALID_CREDENTIALS, "invalid_credentials", t)
            raw.contains("weak", ignoreCase = true) || raw.contains("at least", ignoreCase = true) ->
                ProviderResult.Failure(ProviderFailureKind.WEAK_PASSWORD, "weak_password", t)
            else ->
                ProviderResult.Failure(
                    ProviderFailureKind.OTHER,
                    restErr?.let { "http_${it.statusCode}" } ?: "supabase_error",
                    t
                )
        }
    }

    private fun isIOOrNetworkThrowable(t: Throwable?): Boolean {
        var cur = t
        while (cur != null) {
            if (cur is TimeoutCancellationException ||
                cur is IOException ||
                cur is FirebaseNetworkException
            ) {
                return true
            }
            cur = cur.cause
        }
        return false
    }

    private fun findRateLimit(t: Throwable?): RateLimitAuthException? {
        var cur = t
        while (cur != null) {
            if (cur is RateLimitAuthException) return cur
            cur = cur.cause
        }
        return null
    }
}
