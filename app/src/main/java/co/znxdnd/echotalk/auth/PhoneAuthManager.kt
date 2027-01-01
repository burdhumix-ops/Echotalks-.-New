package co.znxdnd.echotalk.auth

import android.app.Activity
import android.content.Context
import android.util.Log
import co.znxdnd.echotalk.utils.AppDispatchers
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Operation mode when completing Firebase Phone Number authentication.
 */
enum class PhoneAuthMode {
    SIGN_IN,
    LINK_ACCOUNT,
    REAUTHENTICATE
}

/**
 * Verified Firebase user snapshot returned by Phone Auth operations without leaking tokens.
 */
data class PhoneAuthUserSnapshot(
    val uid: String,
    val phoneNumber: String?,
    val displayName: String?
)

/**
 * UI state machine for the two-step SMS verification flow.
 */
sealed class PhoneAuthState {
    data object Idle : PhoneAuthState()

    data class SendingCode(
        val phoneNumber: String,
        val mode: PhoneAuthMode
    ) : PhoneAuthState()

    data class CodeSent(
        val phoneNumber: String,
        val maskedPhoneNumber: String,
        val verificationId: String,
        val resendAvailableAtMs: Long,
        val hasResendToken: Boolean,
        val mode: PhoneAuthMode,
        val isSignedInForLinkOrReauth: Boolean
    ) : PhoneAuthState()

    data class Verifying(
        val phoneNumber: String,
        val maskedPhoneNumber: String,
        val mode: PhoneAuthMode
    ) : PhoneAuthState()

    data class Verified(
        val user: PhoneAuthUserSnapshot,
        val mode: PhoneAuthMode
    ) : PhoneAuthState()

    data class Error(
        val message: String,
        val phoneNumber: String? = null,
        val verificationId: String? = null,
        val canRetryCode: Boolean = false
    ) : PhoneAuthState()
}

/**
 * Callback bridge invoked by [PhoneAuthGateway.startVerification].
 */
interface PhoneVerificationCallbacks {
    fun onCodeSent(verificationId: String, hasResendToken: Boolean)
    fun onAutoVerified(user: PhoneAuthUserSnapshot)
    fun onFailed(error: Throwable)
    fun onTimeout()
}

/**
 * Gateway abstraction enabling deterministic JVM unit testing without live Play Integrity / SMS.
 */
interface PhoneAuthGateway {
    fun hasCurrentUser(): Boolean
    fun startVerification(
        phoneNumber: String,
        activity: Activity,
        timeoutSeconds: Long,
        isResend: Boolean,
        mode: PhoneAuthMode,
        callbacks: PhoneVerificationCallbacks
    )
    suspend fun signInWithCode(verificationId: String, smsCode: String): Result<PhoneAuthUserSnapshot>
    suspend fun linkWithCode(verificationId: String, smsCode: String): Result<PhoneAuthUserSnapshot>
    suspend fun reauthenticateWithCode(verificationId: String, smsCode: String): Result<PhoneAuthUserSnapshot>
    fun clearResendToken()
}

private class FirebasePhoneAuthGateway(private val appContext: Context) : PhoneAuthGateway {

    private val callbackScope = CoroutineScope(SupervisorJob() + AppDispatchers.io)

    @Volatile
    private var resendToken: PhoneAuthProvider.ForceResendingToken? = null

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

    override fun startVerification(
        phoneNumber: String,
        activity: Activity,
        timeoutSeconds: Long,
        isResend: Boolean,
        mode: PhoneAuthMode,
        callbacks: PhoneVerificationCallbacks
    ) {
        val auth = authOrNull()
        if (auth == null) {
            callbacks.onFailed(
                IllegalStateException("Firebase Auth is not initialized. Check app/google-services.json.")
            )
            return
        }

        val firebaseCallbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                callbackScope.launch {
                    val result = applyCredential(auth, credential, mode)
                    result.fold(
                        onSuccess = { callbacks.onAutoVerified(it) },
                        onFailure = { callbacks.onFailed(it) }
                    )
                }
            }

            override fun onVerificationFailed(e: FirebaseException) {
                callbacks.onFailed(e)
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                resendToken = token
                callbacks.onCodeSent(verificationId = verificationId, hasResendToken = true)
            }

            override fun onCodeAutoRetrievalTimeOut(verificationId: String) {
                callbacks.onTimeout()
            }
        }

        try {
            val optionsBuilder = PhoneAuthOptions.newBuilder(auth)
                .setPhoneNumber(phoneNumber)
                .setTimeout(timeoutSeconds, TimeUnit.SECONDS)
                .setActivity(activity)
                .setCallbacks(firebaseCallbacks)

            if (isResend) {
                resendToken?.let { optionsBuilder.setForceResendingToken(it) }
            }

            PhoneAuthProvider.verifyPhoneNumber(optionsBuilder.build())
        } catch (t: Throwable) {
            callbacks.onFailed(t)
        }
    }

    override suspend fun signInWithCode(
        verificationId: String,
        smsCode: String
    ): Result<PhoneAuthUserSnapshot> {
        val auth = authOrNull() ?: return Result.failure(
            IllegalStateException("Firebase Auth is not initialized. Check app/google-services.json.")
        )
        val credential = PhoneAuthProvider.getCredential(verificationId, smsCode)
        return applyCredential(auth, credential, PhoneAuthMode.SIGN_IN)
    }

    override suspend fun linkWithCode(
        verificationId: String,
        smsCode: String
    ): Result<PhoneAuthUserSnapshot> {
        val auth = authOrNull() ?: return Result.failure(
            IllegalStateException("Firebase Auth is not initialized. Check app/google-services.json.")
        )
        val credential = PhoneAuthProvider.getCredential(verificationId, smsCode)
        return applyCredential(auth, credential, PhoneAuthMode.LINK_ACCOUNT)
    }

    override suspend fun reauthenticateWithCode(
        verificationId: String,
        smsCode: String
    ): Result<PhoneAuthUserSnapshot> {
        val auth = authOrNull() ?: return Result.failure(
            IllegalStateException("Firebase Auth is not initialized. Check app/google-services.json.")
        )
        val credential = PhoneAuthProvider.getCredential(verificationId, smsCode)
        return applyCredential(auth, credential, PhoneAuthMode.REAUTHENTICATE)
    }

    private suspend fun applyCredential(
        auth: FirebaseAuth,
        credential: PhoneAuthCredential,
        mode: PhoneAuthMode
    ): Result<PhoneAuthUserSnapshot> {
        return try {
            when (mode) {
                PhoneAuthMode.SIGN_IN -> {
                    val result = auth.signInWithCredential(credential).await()
                    val user = result.user ?: return Result.failure(
                        IllegalStateException("Firebase returned no user for this phone credential.")
                    )
                    Result.success(
                        PhoneAuthUserSnapshot(
                            uid = user.uid,
                            phoneNumber = user.phoneNumber,
                            displayName = user.displayName
                        )
                    )
                }
                PhoneAuthMode.LINK_ACCOUNT -> {
                    val currentUser = auth.currentUser ?: return Result.failure(
                        IllegalStateException("Sign in first before linking a phone number.")
                    )
                    val result = currentUser.linkWithCredential(credential).await()
                    val updated = result.user ?: currentUser
                    Result.success(
                        PhoneAuthUserSnapshot(
                            uid = updated.uid,
                            phoneNumber = updated.phoneNumber,
                            displayName = updated.displayName
                        )
                    )
                }
                PhoneAuthMode.REAUTHENTICATE -> {
                    val currentUser = auth.currentUser ?: return Result.failure(
                        IllegalStateException("Sign in first before re-authenticating.")
                    )
                    currentUser.reauthenticate(credential).await()
                    Result.success(
                        PhoneAuthUserSnapshot(
                            uid = currentUser.uid,
                            phoneNumber = currentUser.phoneNumber,
                            displayName = currentUser.displayName
                        )
                    )
                }
            }
        } catch (ce: CancellationException) {
            if (ce is TimeoutCancellationException) Result.failure(ce) else throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    override fun clearResendToken() {
        resendToken = null
    }
}

/**
 * Coordinates Firebase Phone Number authentication (sign-in, linking, and re-authentication).
 *
 * Security invariants:
 * - Requires strict E.164 phone numbers (`+` followed by 7-15 digits).
 * - Enforces a 60-second resend cooldown to prevent SMS flooding / quota abuse.
 * - Keeps verification IDs and resend tokens strictly in memory and wipes them on completion or cancel.
 * - Never logs raw phone numbers, OTP codes, verification IDs, or resend tokens.
 */
class PhoneAuthManager private constructor(context: Context) {

    companion object {
        private const val TAG = "PhoneAuth"
        const val VERIFICATION_TIMEOUT_SECONDS = 60L
        const val RESEND_COOLDOWN_MS = 60_000L
        const val PROVIDER_TIMEOUT_MS = 15_000L

        private val E164_REGEX = Regex("^\\+[1-9][0-9]{6,14}$")
        private val OTP_REGEX = Regex("^[0-9]{4,8}$")

        @Volatile
        private var instance: PhoneAuthManager? = null

        fun getInstance(context: Context): PhoneAuthManager {
            return instance ?: synchronized(this) {
                instance ?: PhoneAuthManager(context.applicationContext).also { instance = it }
            }
        }

        /**
         * Normalizes phone number input into E.164 format by removing spaces, dashes, and parentheses.
         */
        internal fun normalizePhoneNumber(raw: String): String {
            val trimmed = raw.trim()
            val cleaned = buildString(trimmed.length) {
                for (ch in trimmed) {
                    if (ch.isDigit() || (ch == '+' && isEmpty())) {
                        append(ch)
                    }
                }
            }
            return cleaned
        }

        internal fun isValidPhoneNumber(raw: String): Boolean =
            E164_REGEX.matches(normalizePhoneNumber(raw))

        internal fun normalizeSmsCode(raw: String): String =
            raw.filter { it.isDigit() }

        internal fun isValidSmsCode(raw: String): Boolean =
            OTP_REGEX.matches(normalizeSmsCode(raw))

        /**
         * Masks a normalized phone number for UI display without exposing full PII.
         */
        internal fun maskPhoneNumber(e164: String): String {
            val normalized = normalizePhoneNumber(e164)
            if (normalized.length <= 4) return "••••"
            val tail = normalized.takeLast(4)
            return "•••• $tail"
        }

        internal fun mapPhoneAuthError(error: Throwable): String {
            val code = (error as? FirebaseAuthException)?.errorCode?.uppercase(Locale.US)
            return when {
                error is TimeoutCancellationException ->
                    "Request timed out. Check your connection and try again."
                error is FirebaseNetworkException || error is IOException ->
                    "Network unavailable. Check your connection and try again."
                error is FirebaseTooManyRequestsException ||
                    code == "ERROR_TOO_MANY_REQUESTS" ||
                    code == "ERROR_QUOTA_EXCEEDED" ->
                    "SMS quota exceeded or too many requests. Wait before trying again."
                error is FirebaseAuthUserCollisionException ||
                    code == "ERROR_CREDENTIAL_ALREADY_IN_USE" ->
                    "This phone number is already linked to another account."
                code == "ERROR_PROVIDER_ALREADY_LINKED" ->
                    "A phone number is already linked to this account."
                code == "ERROR_USER_MISMATCH" ->
                    "This phone number belongs to a different account than the one currently signed in."
                code == "ERROR_INVALID_PHONE_NUMBER" || code == "ERROR_MISSING_PHONE_NUMBER" ->
                    "Enter a valid phone number in international format (for example, +15551234567)."
                code == "ERROR_INVALID_VERIFICATION_CODE" ||
                    (error is FirebaseAuthInvalidCredentialsException && code != "ERROR_INVALID_PHONE_NUMBER") ->
                    "The verification code is incorrect. Double-check the SMS and try again."
                code == "ERROR_SESSION_EXPIRED" ->
                    "The verification code expired. Request a new SMS code."
                code == "ERROR_OPERATION_NOT_ALLOWED" ->
                    "Phone sign-in is disabled in Firebase Console. Enable Authentication -> Sign-in method -> Phone."
                code == "ERROR_APP_NOT_AUTHORIZED" ||
                    code == "ERROR_MISSING_CLIENT_IDENTIFIER" ||
                    code == "ERROR_CAPTCHA_CHECK_FAILED" ->
                    "App verification failed. Confirm your SHA-1/SHA-256 fingerprints are registered in Firebase Console."
                error is IllegalStateException ->
                    error.message?.takeIf { it.isNotBlank() }
                        ?: "Could not complete phone verification. Please try again."
                else ->
                    "Could not complete phone verification. Please try again."
            }
        }

        internal fun resetForTesting() {
            synchronized(this) {
                instance?.reset()
                instance = null
            }
        }
    }

    private val defaultGateway = FirebasePhoneAuthGateway(context)

    @Volatile
    internal var gatewayForTesting: PhoneAuthGateway? = null

    @Volatile
    internal var timeoutMsForTesting: Long = PROVIDER_TIMEOUT_MS

    private val gateway: PhoneAuthGateway
        get() = gatewayForTesting ?: defaultGateway

    private val _state = MutableStateFlow<PhoneAuthState>(PhoneAuthState.Idle)
    val state: StateFlow<PhoneAuthState> = _state.asStateFlow()

    @Volatile
    private var activeVerificationId: String? = null

    @Volatile
    private var activePhoneNumber: String? = null

    @Volatile
    private var activeMode: PhoneAuthMode = PhoneAuthMode.SIGN_IN

    @Volatile
    private var lastSentAtMs: Long = 0L

    fun hasCurrentUser(): Boolean = gateway.hasCurrentUser()

    /**
     * Starts or resends SMS phone verification for [rawPhoneNumber].
     */
    fun sendVerificationCode(
        rawPhoneNumber: String,
        activity: Activity,
        mode: PhoneAuthMode = PhoneAuthMode.SIGN_IN,
        isResend: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): Result<Unit> {
        val normalized = normalizePhoneNumber(rawPhoneNumber)
        if (!isValidPhoneNumber(normalized)) {
            val msg = "Enter a valid phone number in international format (for example, +15551234567)."
            _state.value = PhoneAuthState.Error(message = msg, phoneNumber = normalized)
            return Result.failure(IllegalArgumentException(msg))
        }

        if (isResend && lastSentAtMs > 0L) {
            val elapsed = nowMs - lastSentAtMs
            if (elapsed in 0L until RESEND_COOLDOWN_MS) {
                val waitSec = ((RESEND_COOLDOWN_MS - elapsed + 999L) / 1000L).coerceAtLeast(1L)
                val msg = "Please wait ${waitSec}s before requesting another code."
                _state.value = PhoneAuthState.Error(
                    message = msg,
                    phoneNumber = normalized,
                    verificationId = activeVerificationId,
                    canRetryCode = !activeVerificationId.isNullOrBlank()
                )
                return Result.failure(IllegalStateException(msg))
            }
        }

        activePhoneNumber = normalized
        activeMode = mode
        _state.value = PhoneAuthState.SendingCode(phoneNumber = normalized, mode = mode)

        val callbacks = object : PhoneVerificationCallbacks {
            override fun onCodeSent(verificationId: String, hasResendToken: Boolean) {
                activeVerificationId = verificationId
                lastSentAtMs = nowMs
                _state.value = PhoneAuthState.CodeSent(
                    phoneNumber = normalized,
                    maskedPhoneNumber = maskPhoneNumber(normalized),
                    verificationId = verificationId,
                    resendAvailableAtMs = nowMs + RESEND_COOLDOWN_MS,
                    hasResendToken = hasResendToken,
                    mode = mode,
                    isSignedInForLinkOrReauth = gateway.hasCurrentUser()
                )
                Log.i(TAG, "Phone verification code dispatched (mode=${mode.name}, resend=$isResend)")
            }

            override fun onAutoVerified(user: PhoneAuthUserSnapshot) {
                clearSensitiveInMemory()
                _state.value = PhoneAuthState.Verified(user = user, mode = mode)
                Log.i(TAG, "Phone verification auto-completed (mode=${mode.name})")
            }

            override fun onFailed(error: Throwable) {
                val code = (error as? FirebaseAuthException)?.errorCode ?: error::class.java.simpleName
                Log.w(TAG, "Phone verification failed (mode=${mode.name}, code=$code)")
                _state.value = PhoneAuthState.Error(
                    message = mapPhoneAuthError(error),
                    phoneNumber = normalized,
                    verificationId = activeVerificationId,
                    canRetryCode = !activeVerificationId.isNullOrBlank()
                )
            }

            override fun onTimeout() {
                Log.i(TAG, "SMS auto-retrieval timed out; manual entry remains active")
            }
        }

        gateway.startVerification(
            phoneNumber = normalized,
            activity = activity,
            timeoutSeconds = VERIFICATION_TIMEOUT_SECONDS,
            isResend = isResend,
            mode = mode,
            callbacks = callbacks
        )
        return Result.success(Unit)
    }

    /**
     * Completes sign-in, linking, or re-authentication with the SMS verification code.
     */
    suspend fun verifyCode(
        rawSmsCode: String,
        verificationIdOverride: String? = null,
        modeOverride: PhoneAuthMode? = null
    ): Result<PhoneAuthUserSnapshot> = withContext(AppDispatchers.io) {
        val code = normalizeSmsCode(rawSmsCode)
        if (!isValidSmsCode(code)) {
            val msg = "Enter the verification code from your SMS."
            return@withContext Result.failure(IllegalArgumentException(msg))
        }
        val verificationId = (verificationIdOverride ?: activeVerificationId)?.trim().orEmpty()
        if (verificationId.isEmpty()) {
            val msg = "Request a verification code first."
            return@withContext Result.failure(IllegalStateException(msg))
        }
        val mode = modeOverride ?: activeMode
        val phone = activePhoneNumber.orEmpty()
        _state.value = PhoneAuthState.Verifying(
            phoneNumber = phone,
            maskedPhoneNumber = maskPhoneNumber(phone),
            mode = mode
        )
        try {
            val res = withTimeout(timeoutMsForTesting) {
                when (mode) {
                    PhoneAuthMode.SIGN_IN -> gateway.signInWithCode(verificationId, code)
                    PhoneAuthMode.LINK_ACCOUNT -> gateway.linkWithCode(verificationId, code)
                    PhoneAuthMode.REAUTHENTICATE -> gateway.reauthenticateWithCode(verificationId, code)
                }
            }
            res.fold(
                onSuccess = { user ->
                    clearSensitiveInMemory()
                    _state.value = PhoneAuthState.Verified(user = user, mode = mode)
                    Log.i(TAG, "Phone auth action completed (mode=${mode.name})")
                    Result.success(user)
                },
                onFailure = { err ->
                    val errCode = (err as? FirebaseAuthException)?.errorCode ?: err::class.java.simpleName
                    val mapped = mapPhoneAuthError(err)
                    Log.w(TAG, "Phone auth verify failed (mode=${mode.name}, code=$errCode)")
                    _state.value = PhoneAuthState.Error(
                        message = mapped,
                        phoneNumber = phone.takeIf { it.isNotBlank() },
                        verificationId = verificationId,
                        canRetryCode = errCode != "ERROR_SESSION_EXPIRED"
                    )
                    Result.failure(Exception(mapped, err))
                }
            )
        } catch (te: TimeoutCancellationException) {
            val mapped = mapPhoneAuthError(te)
            Log.w(TAG, "Phone auth verify timed out (mode=${mode.name})")
            _state.value = PhoneAuthState.Error(
                message = mapped,
                phoneNumber = phone.takeIf { it.isNotBlank() },
                verificationId = verificationId,
                canRetryCode = true
            )
            Result.failure(Exception(mapped, te))
        }
    }

    /**
     * Switches back to the phone number entry step while clearing active verification tokens.
     */
    fun changePhoneNumber() {
        clearSensitiveInMemory()
        _state.value = PhoneAuthState.Idle
    }

    /**
     * Resets the phone auth state machine and wipes in-memory verification tokens.
     */
    fun reset() {
        clearSensitiveInMemory()
        _state.value = PhoneAuthState.Idle
    }

    private fun clearSensitiveInMemory() {
        activeVerificationId = null
        activePhoneNumber = null
        lastSentAtMs = 0L
        gateway.clearResendToken()
    }
}
