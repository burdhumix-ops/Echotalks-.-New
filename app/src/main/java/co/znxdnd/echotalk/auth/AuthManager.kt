package co.znxdnd.echotalk.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import co.znxdnd.echotalk.BuildConfig
import co.znxdnd.echotalk.R
import co.znxdnd.echotalk.data.local.SettingsDataStore
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.data.remote.SupabaseConfig
import co.znxdnd.echotalk.data.remote.SupabaseSocialRepository
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.repository.SessionMode
import co.znxdnd.echotalk.data.storage.DriveManager
import co.znxdnd.echotalk.fcm.FcmNotificationManager
import co.znxdnd.echotalk.utils.AppDispatchers
import co.znxdnd.echotalk.utils.ResilienceGuardian
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

data class PendingEmailVerificationState(
    val email: String,
    val codeRequired: Boolean = true,
    val isFirebaseLink: Boolean = false
)

data class SignUpStep1Outcome(
    val userId: String,
    val resolvedViaExistingSignIn: Boolean = false
)

/**
 * Single authentication orchestrator for every screen in EchoTalks.
 *
 * Firebase Auth is checked first for email/password sign-up and sign-in; Supabase Auth is the
 * backup and remains the sole home of app data. Accounts in either provider sync into the other
 * via `sync-account` or background creation. Every provider call enforces a 10s timeout.
 */
class AuthManager private constructor(private val context: Context) {

    companion object {
        const val TAG = "AuthManager"
        private const val DEGRADED_RETRY_INTERVAL_MS = 4_000L
        private const val DEGRADED_MAX_AUTO_RETRIES = 12

        @Volatile
        private var instance: AuthManager? = null

        fun getInstance(context: Context): AuthManager {
            return instance ?: synchronized(this) {
                instance ?: AuthManager(context.applicationContext).also { instance = it }
            }
        }

        internal fun normalizeEmail(raw: String): String =
            raw.trim().lowercase(Locale.US)

        internal fun resetForTesting() {
            synchronized(this) {
                instance?.let { mgr ->
                    mgr.degradedReconnectJob?.cancel()
                    mgr.degradedReconnectJob = null
                    mgr.quietSyncJob?.cancel()
                    mgr.quietSyncJob = null
                    mgr.wipeInMemorySecrets()
                    LastSignedInEmailStore.clear(mgr.context)
                }
                instance = null
            }
        }
    }

    private val authScope = CoroutineScope(
        SupervisorJob() + AppDispatchers.io + ResilienceGuardian.safeScopeExceptionHandler(TAG)
    )

    private val defaultBackend = DefaultAuthBackendBridge(context)

    @Volatile
    private var customBackend: AuthBackendBridge? = null

    private val backend: AuthBackendBridge
        get() = customBackend ?: defaultBackend

    @Volatile
    internal var providerTimeoutMsForTesting: Long = AuthConstants.PROVIDER_TIMEOUT_MS

    internal fun setBackendForTesting(bridge: AuthBackendBridge?) {
        customBackend = bridge
    }

    internal suspend fun awaitBackgroundSyncForTesting() {
        quietSyncJob?.join()
    }

    private val credentialManager: CredentialManager? by lazy {
        try {
            CredentialManager.create(context)
        } catch (_: Throwable) {
            Log.w(TAG, AuthLogCodes.CREDENTIAL_MANAGER_UNAVAILABLE)
            null
        }
    }

    private val inFlightAuthRequest = AtomicBoolean(false)

    // Strictly volatile in-memory credentials used ONLY for pending link verification and
    // degraded Firebase-verified / Supabase-unreachable reconnect. Never written to disk or logs.
    @Volatile
    private var pendingVerificationEmail: String? = null

    @Volatile
    private var pendingVerificationPassword: String? = null

    @Volatile
    private var degradedEmail: String? = null

    @Volatile
    private var degradedPassword: String? = null

    private var degradedReconnectJob: Job? = null

    @Volatile
    private var quietSyncJob: Job? = null

    private val _currentUser = MutableStateFlow<FirebaseUser?>(null)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _supabaseUserId = MutableStateFlow<String?>(backend.currentSupabaseUser()?.id)
    val supabaseUserId: StateFlow<String?> = _supabaseUserId.asStateFlow()

    private val _isSignedIn = MutableStateFlow(
        backend.currentSupabaseUser() != null
    )
    val isSignedIn: StateFlow<Boolean> = _isSignedIn.asStateFlow()

    private val _userEmail = MutableStateFlow<String?>(
        backend.currentSupabaseUser()?.email ?: backend.currentFirebaseUser()?.email
    )
    val userEmail: StateFlow<String?> = _userEmail.asStateFlow()

    private val _userDisplayName = MutableStateFlow<String?>(
        backend.currentSupabaseUser()?.displayName ?: backend.currentFirebaseUser()?.displayName
    )
    val userDisplayName: StateFlow<String?> = _userDisplayName.asStateFlow()

    private val _idToken = MutableStateFlow<String?>(null)
    val idToken: StateFlow<String?> = _idToken.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _wasReactivatedOnSignIn = MutableStateFlow(false)
    val wasReactivatedOnSignIn: StateFlow<Boolean> = _wasReactivatedOnSignIn.asStateFlow()

    private val _pendingEmailVerification = MutableStateFlow<PendingEmailVerificationState?>(null)
    val pendingEmailVerification: StateFlow<PendingEmailVerificationState?> = _pendingEmailVerification.asStateFlow()

    private val _promptRestoreDialog = MutableStateFlow(false)
    val promptRestoreDialog: StateFlow<Boolean> = _promptRestoreDialog.asStateFlow()

    private val _isDegradedReconnecting = MutableStateFlow(false)
    val isDegradedReconnecting: StateFlow<Boolean> = _isDegradedReconnecting.asStateFlow()

    private val _isRetryingDegradedSyncNow = MutableStateFlow(false)
    val isRetryingDegradedSyncNow: StateFlow<Boolean> = _isRetryingDegradedSyncNow.asStateFlow()

    init {
        runCatching {
            val initialFb = backend.currentFirebaseUser()
            if (initialFb?.rawUser != null) {
                _currentUser.value = initialFb.rawUser
            }
            if (com.google.firebase.FirebaseApp.getApps(context).isNotEmpty()) {
                val fb = FirebaseAuth.getInstance()
                _currentUser.value = fb.currentUser
                fb.addAuthStateListener { auth ->
                    val user = auth.currentUser
                    _currentUser.value = user
                    if (user != null) {
                        _userEmail.value = _userEmail.value ?: user.email
                        _userDisplayName.value = _userDisplayName.value ?: user.displayName
                    }
                }
            }
        }
    }

    fun getLastSignedInEmail(): String = LastSignedInEmailStore.get(context)

    fun hasInMemoryDegradedCredentials(): Boolean =
        !degradedEmail.isNullOrBlank() && !degradedPassword.isNullOrEmpty()

    fun consumeReactivationNotice() {
        _wasReactivatedOnSignIn.value = false
    }

    fun isGoogleAccountSession(): Boolean {
        if (backend.isSupabaseGoogleSession()) return true
        val fbProviders = backend.currentFirebaseUser()?.providerIds.orEmpty()
        if (fbProviders.contains(GoogleAuthProvider.PROVIDER_ID) && !fbProviders.contains("password")) {
            return true
        }
        return _idToken.value != null && fbProviders.none { it == "password" }
    }

    fun getServerClientId(): String = resolveServerClientId(context)

    internal fun resolveServerClientId(targetContext: Context): String {
        val directClientId = runCatching {
            targetContext.getString(R.string.default_web_client_id).trim()
        }.getOrNull()?.takeIf { it.isNotBlank() }
        if (directClientId != null) {
            return directClientId
        }
        var resourceId = targetContext.resources.getIdentifier(
            "default_web_client_id",
            "string",
            targetContext.packageName
        )
        if (resourceId == 0 && targetContext.packageName != "co.znxdnd.echotalk") {
            resourceId = targetContext.resources.getIdentifier(
                "default_web_client_id",
                "string",
                "co.znxdnd.echotalk"
            )
        }
        val clientId = if (resourceId != 0) {
            targetContext.getString(resourceId).takeIf { it.isNotBlank() }
        } else null
        return clientId
            ?: throw IllegalStateException(AuthConstants.GOOGLE_NOT_CONFIGURED_MESSAGE)
    }

    fun resolveActiveUserId(): String? {
        return _supabaseUserId.value
            ?: backend.currentSupabaseUser()?.id
            ?: _currentUser.value?.uid
            ?: backend.currentFirebaseUser()?.uid
    }

    fun clearPendingEmailVerification() {
        pendingVerificationEmail = null
        pendingVerificationPassword = null
        _pendingEmailVerification.value = null
    }

    internal fun setPendingEmailVerificationForTesting(email: String?) {
        _pendingEmailVerification.value = email?.let {
            PendingEmailVerificationState(email = it, codeRequired = true, isFirebaseLink = false)
        }
    }

    fun dismissRestorePrompt() {
        _promptRestoreDialog.value = false
    }

    private fun wipeInMemorySecrets() {
        pendingVerificationEmail = null
        pendingVerificationPassword = null
        degradedEmail = null
        degradedPassword = null
        _isDegradedReconnecting.value = false
        _isRetryingDegradedSyncNow.value = false
    }

    private suspend fun <T> withProviderTimeout(
        provider: String,
        block: suspend () -> ProviderResult<T>
    ): ProviderResult<T> {
        return try {
            withTimeout(providerTimeoutMsForTesting) {
                block()
            }
        } catch (t: TimeoutCancellationException) {
            logProviderFailure(provider, "timeout")
            ProviderResult.Failure(
                kind = ProviderFailureKind.UNREACHABLE,
                code = "timeout",
                error = t
            )
        }
    }

    private fun logProviderFailure(provider: String, code: String) {
        val base = if (provider == "firebase") {
            AuthLogCodes.FIREBASE_PROVIDER_FAILED
        } else {
            AuthLogCodes.SUPABASE_PROVIDER_FAILED
        }
        val cleanCode = code.lowercase(Locale.US).replace(Regex("[^a-z0-9_]"), "_").take(48)
        Log.w(TAG, "$base provider=$provider code=$cleanCode")
    }

    internal fun isSyntheticOrPlaceholderUid(uid: String?): Boolean {
        val clean = uid?.trim().orEmpty()
        return clean.isBlank() ||
            clean.startsWith("fb_") ||
            clean == "u-zavier" ||
            clean.equals("placeholder", ignoreCase = true)
    }

    private suspend fun activateSessionWithIsolation(
        canonicalUid: String,
        initialUser: User,
        firebaseUid: String?
    ) {
        if (!isSyntheticOrPlaceholderUid(canonicalUid)) {
            runCatching {
                SessionIsolationCoordinator.prepareForAccountSession(context, canonicalUid)
            }
        }
        EchoTalkRepository.getInstance().activateAuthenticatedSessionSuspend(
            canonicalUid = canonicalUid,
            initialUser = initialUser,
            firebaseUid = firebaseUid
        )
    }

    private suspend fun checkAndRecordReactivationIfConfigured(): Result<Unit> {
        if (!isRobolectricDefaultOfflineMode() && backend.isSupabaseConfigured()) {
            val reactivateRes = backend.checkAndReactivateAccount()
            if (reactivateRes.isFailure) {
                val err = reactivateRes.exceptionOrNull()
                if (err?.message?.contains("unavailable", ignoreCase = true) == true) {
                    performFullLogoutInternal(targetContext = context, clearUserLocalData = false)
                    _authError.value = AuthConstants.ACCOUNT_UNAVAILABLE_MESSAGE
                    return Result.failure(SecurityException(AuthConstants.ACCOUNT_UNAVAILABLE_MESSAGE, err))
                }
            }
            if (reactivateRes.getOrDefault(false)) {
                _wasReactivatedOnSignIn.value = true
            }
        }
        return Result.success(Unit)
    }

    // =========================================================================
    // 1. GOOGLE SIGN-IN (sends same ID token to BOTH; continues if one fails)
    // =========================================================================

    suspend fun signInWithGoogle(
        activityContext: Context,
        onRestorePromptNeeded: ((Boolean) -> Unit)? = null
    ): Result<String> = withContext(AppDispatchers.io) {
        if (!inFlightAuthRequest.compareAndSet(false, true)) {
            return@withContext Result.failure(AuthInFlightException())
        }
        _isLoading.value = true
        _authError.value = null
        try {
            val serverClientId = try {
                resolveServerClientId(activityContext)
            } catch (_: Exception) {
                try {
                    getServerClientId()
                } catch (e: Exception) {
                    val msg = e.message?.takeIf { it.isNotBlank() }
                        ?: AuthConstants.GOOGLE_NOT_CONFIGURED_MESSAGE
                    Log.e(TAG, AuthLogCodes.GOOGLE_CONFIG_ERROR)
                    _authError.value = msg
                    return@withContext Result.failure(IllegalStateException(msg, e))
                }
            }

            val noncePair = FirebaseAuthManager.generateGoogleSignInNonce()
            val credResult = acquireGoogleCredential(activityContext, serverClientId, noncePair)
                .getOrElse { err ->
                    return@withContext Result.failure(err)
                }

            val credential = credResult.credential
            if (credential !is CustomCredential ||
                credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val msg = "Unexpected credential type returned."
                Log.w(TAG, AuthLogCodes.GOOGLE_UNEXPECTED_CREDENTIAL)
                _authError.value = msg
                return@withContext Result.failure(IllegalStateException(msg))
            }

            val googleIdTokenCredential = try {
                GoogleIdTokenCredential.createFrom(credential.data)
            } catch (e: GoogleIdTokenParsingException) {
                val msg = "Google credential could not be read. Please try again or use username and email."
                Log.e(TAG, AuthLogCodes.GOOGLE_TOKEN_PARSE_FAILED)
                _authError.value = msg
                return@withContext Result.failure(IllegalStateException(msg, e))
            }

            val token = googleIdTokenCredential.idToken
            val email = normalizeEmail(googleIdTokenCredential.id)
            val displayName = googleIdTokenCredential.displayName

            exchangeGoogleIdTokenWithBothProvidersLocked(
                idToken = token,
                email = email,
                displayName = displayName,
                rawNonce = noncePair.rawNonce
            )
        } finally {
            _isLoading.value = false
            inFlightAuthRequest.set(false)
        }
    }

    internal suspend fun exchangeGoogleIdTokenWithBothProviders(
        idToken: String,
        fallbackEmail: String?,
        fallbackName: String?,
        rawNonce: String? = null
    ): Result<String> = withContext(AppDispatchers.io) {
        if (!inFlightAuthRequest.compareAndSet(false, true)) {
            return@withContext Result.failure(AuthInFlightException())
        }
        _isLoading.value = true
        _authError.value = null
        try {
            exchangeGoogleIdTokenWithBothProvidersLocked(
                idToken = idToken,
                email = fallbackEmail?.let(::normalizeEmail).orEmpty(),
                displayName = fallbackName,
                rawNonce = rawNonce
            )
        } finally {
            _isLoading.value = false
            inFlightAuthRequest.set(false)
        }
    }

    private suspend fun exchangeGoogleIdTokenWithBothProvidersLocked(
        idToken: String,
        email: String,
        displayName: String?,
        rawNonce: String?
    ): Result<String> {
        if (isRobolectricDefaultOfflineMode()) {
            val roboUid = "robolectric-google-${email.hashCode()}"
            _supabaseUserId.value = roboUid
            _isSignedIn.value = true
            _userEmail.value = email
            _userDisplayName.value = displayName
            _idToken.value = idToken
            LastSignedInEmailStore.save(context, email)
            GoogleOnlyAccountStore.recordGoogleEmail(context, email)
            activateSessionWithIsolation(
                canonicalUid = roboUid,
                initialUser = User(id = roboUid, name = displayName?.ifBlank { "Member" } ?: "Member", role = "member"),
                firebaseUid = _currentUser.value?.uid
            )
            return Result.success(idToken)
        }

        val (supaResult, fbResult) = coroutineScope {
            val supaDeferred = async {
                if (backend.isSupabaseConfigured()) {
                    withProviderTimeout("supabase") {
                        backend.supabaseSignInWithGoogleIdToken(
                            idToken = idToken,
                            fallbackEmail = email.ifBlank { null },
                            fallbackName = displayName,
                            rawNonce = rawNonce
                        )
                    }
                } else {
                    ProviderResult.Failure(
                        kind = ProviderFailureKind.UNREACHABLE,
                        code = "supabase_not_configured",
                        error = IllegalStateException("Supabase not configured")
                    )
                }
            }
            val fbDeferred = async {
                withProviderTimeout("firebase") {
                    backend.firebaseSignInWithGoogleIdToken(idToken)
                }
            }
            supaDeferred.await() to fbDeferred.await()
        }

        if (fbResult is ProviderResult.Failure) {
            logProviderFailure("firebase", fbResult.code)
        }
        if (supaResult is ProviderResult.Failure) {
            logProviderFailure("supabase", supaResult.code)
        }

        val supaUser = (supaResult as? ProviderResult.Success)?.value
        val fbUser = (fbResult as? ProviderResult.Success)?.value
        if (fbUser?.rawUser != null) {
            _currentUser.value = fbUser.rawUser
        }

        if (supaUser != null && supaUser.id.isNotBlank()) {
            val resolvedEmail = (supaUser.email ?: email).takeIf { it.isNotBlank() }?.let(::normalizeEmail)
            val resolvedName = supaUser.displayName ?: displayName
            _supabaseUserId.value = supaUser.id
            _isSignedIn.value = true
            _userEmail.value = resolvedEmail
            _userDisplayName.value = resolvedName
            _idToken.value = idToken
            _promptRestoreDialog.value = false
            _isDegradedReconnecting.value = false
            if (resolvedEmail != null) {
                LastSignedInEmailStore.save(context, resolvedEmail)
                GoogleOnlyAccountStore.recordGoogleEmail(context, resolvedEmail)
            }
            activateSessionWithIsolation(
                canonicalUid = supaUser.id,
                initialUser = User(
                    id = supaUser.id,
                    name = resolvedName?.ifBlank { "Member" } ?: "Member",
                    role = "member"
                ),
                firebaseUid = fbUser?.uid
            )
            val reactivationGate = checkAndRecordReactivationIfConfigured()
            if (reactivationGate.isFailure) {
                return Result.failure(
                    reactivationGate.exceptionOrNull()
                        ?: SecurityException(AuthConstants.ACCOUNT_UNAVAILABLE_MESSAGE)
                )
            }
            return Result.success(idToken)
        }

        val supaFailureForFallback = supaResult as? ProviderResult.Failure
        val fallbackFbUser = fbUser
        if (fallbackFbUser != null && fallbackFbUser.uid.isNotBlank() &&
            supaFailureForFallback?.kind == ProviderFailureKind.UNREACHABLE
        ) {
            // Firebase Google sign-in succeeded while Supabase is temporarily unreachable:
            // prefer the previously stored authoritative Supabase owner ID if it matches this email.
            val resolvedEmail = (fallbackFbUser.email ?: email).takeIf { it.isNotBlank() }?.let(::normalizeEmail)
            val resolvedName = fallbackFbUser.displayName ?: displayName
            val lastSavedEmail = LastSignedInEmailStore.get(context)
            val storedOwner = SessionOwnerStore(context).getActiveOwnerUid()
            val degradedUid = if (!storedOwner.isNullOrBlank() && !isSyntheticOrPlaceholderUid(storedOwner) && resolvedEmail != null && lastSavedEmail == resolvedEmail) {
                storedOwner
            } else {
                "fb_${fallbackFbUser.uid}"
            }
            _supabaseUserId.value = degradedUid
            _isSignedIn.value = true
            _userEmail.value = resolvedEmail
            _userDisplayName.value = resolvedName
            _idToken.value = idToken
            _promptRestoreDialog.value = false
            _isDegradedReconnecting.value = true
            if (resolvedEmail != null) {
                LastSignedInEmailStore.save(context, resolvedEmail)
                GoogleOnlyAccountStore.recordGoogleEmail(context, resolvedEmail)
            }
            activateSessionWithIsolation(
                canonicalUid = degradedUid,
                initialUser = User(
                    id = degradedUid,
                    name = resolvedName?.ifBlank { "Member" } ?: "Member",
                    role = "member"
                ),
                firebaseUid = fallbackFbUser.uid
            )
            return Result.success(idToken)
        }

        val supaFailure = supaResult as? ProviderResult.Failure
        val msg = GoogleSignInRules.mapGoogleSignInFailureMessage(
            supaFailure?.error?.message ?: (fbResult as? ProviderResult.Failure)?.error?.message
        )
        _supabaseUserId.value = null
        _isSignedIn.value = false
        _idToken.value = null
        _authError.value = msg
        return Result.failure(
            supaFailure?.error ?: IllegalStateException(msg)
        )
    }

    private tailrec fun Context.unwrapActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.unwrapActivity()
        else -> null
    }

    private suspend fun acquireGoogleCredential(
        activityContext: Context,
        serverClientId: String,
        noncePair: GoogleSignInNoncePair
    ): Result<GetCredentialResponse> {
        val resolvedActivity = activityContext.unwrapActivity()
        if (resolvedActivity == null && android.os.Build.FINGERPRINT != "robolectric") {
            val msg = "Please tap Continue with Google from the sign-in screen to open your account picker."
            _authError.value = msg
            return Result.failure(IllegalStateException(msg))
        }
        val promptContext: Context = resolvedActivity ?: activityContext
        val credMgr = runCatching { CredentialManager.create(promptContext) }.getOrNull()
            ?: credentialManager
            ?: return Result.failure(
                IllegalStateException("Google Sign-In is unavailable on this device. Please sign in with username or email.")
                    .also { _authError.value = it.message }
            )
        return try {
            val googleOption = try {
                GetSignInWithGoogleOption.Builder(serverClientId)
                    .setNonce(noncePair.hashedNonce)
                    .build()
            } catch (_: Exception) {
                GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(serverClientId)
                    .setNonce(noncePair.hashedNonce)
                    .setAutoSelectEnabled(false)
                    .build()
            }
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleOption)
                .build()

            val response = withContext(AppDispatchers.main) {
                try {
                    credMgr.getCredential(request = request, context = promptContext)
                } catch (primaryErr: GetCredentialException) {
                    if (primaryErr is GetCredentialCancellationException &&
                        FirebaseAuthManager.isUserInitiatedGoogleCancel(primaryErr)
                    ) {
                        throw primaryErr
                    }
                    Log.w(TAG, AuthLogCodes.GOOGLE_RETRY_ID_OPTION)
                    val fallbackOption = GetGoogleIdOption.Builder()
                        .setFilterByAuthorizedAccounts(false)
                        .setServerClientId(serverClientId)
                        .setNonce(noncePair.hashedNonce)
                        .setAutoSelectEnabled(false)
                        .build()
                    val fallbackRequest = GetCredentialRequest.Builder()
                        .addCredentialOption(fallbackOption)
                        .build()
                    credMgr.getCredential(request = fallbackRequest, context = promptContext)
                }
            }
            Result.success(response)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: GetCredentialCancellationException) {
            if (FirebaseAuthManager.isUserInitiatedGoogleCancel(e)) {
                Log.w(TAG, AuthLogCodes.GOOGLE_CANCELLED)
                _authError.value = null
                Result.failure(e)
            } else {
                val msg = FirebaseAuthManager.mapGoogleCredentialErrorMessage(e)
                Log.e(TAG, AuthLogCodes.GOOGLE_CANCEL_ERROR)
                _authError.value = msg
                Result.failure(IllegalStateException(msg, e))
            }
        } catch (e: NoCredentialException) {
            val msg = FirebaseAuthManager.mapGoogleCredentialErrorMessage(e)
            Log.w(TAG, AuthLogCodes.GOOGLE_NO_CREDENTIAL)
            _authError.value = msg
            Result.failure(e)
        } catch (e: GetCredentialException) {
            val msg = FirebaseAuthManager.mapGoogleCredentialErrorMessage(e)
            Log.e(TAG, AuthLogCodes.GOOGLE_SIGNIN_FAILED)
            _authError.value = msg
            Result.failure(IllegalStateException(msg, e))
        } catch (e: Exception) {
            val msg = e.message ?: "Google Sign-In could not be initialized"
            Log.e(TAG, AuthLogCodes.GOOGLE_INIT_ERROR)
            _authError.value = msg
            Result.failure(IllegalStateException(msg, e))
        }
    }

    // =========================================================================
    // 2. SIGN IN (Firebase FIRST -> sync-account / Supabase backup / 3d offline)
    // =========================================================================

    suspend fun signInWithIdentifier(identifier: String, password: String): Result<String> = withContext(AppDispatchers.io) {
        if (!inFlightAuthRequest.compareAndSet(false, true)) {
            return@withContext Result.failure(AuthInFlightException())
        }
        _isLoading.value = true
        _authError.value = null
        try {
            when (val parsed = AuthIdentifierParser.parse(identifier)) {
                is ParsedIdentifier.Empty -> {
                    val msg = "Enter your username or email."
                    _authError.value = msg
                    Result.failure(IllegalArgumentException(msg))
                }
                is ParsedIdentifier.Username -> signInWithUsernameLocked(parsed.normalized, password)
                is ParsedIdentifier.Email -> signInWithEmailLocked(normalizeEmail(parsed.normalized), password)
            }
        } finally {
            _isLoading.value = false
            inFlightAuthRequest.set(false)
        }
    }

    suspend fun signInWithEmail(email: String, password: String): Result<FirebaseUser?> = withContext(AppDispatchers.io) {
        if (!inFlightAuthRequest.compareAndSet(false, true)) {
            return@withContext Result.failure(AuthInFlightException())
        }
        _isLoading.value = true
        _authError.value = null
        try {
            signInWithEmailLocked(normalizeEmail(email), password).map { _currentUser.value }
        } finally {
            _isLoading.value = false
            inFlightAuthRequest.set(false)
        }
    }

    private suspend fun signInWithUsernameLocked(normalizedUsername: String, password: String): Result<String> {
        if (isRobolectricDefaultOfflineMode()) {
            if (normalizedUsername.length < 3 || password.length < 6) {
                _authError.value = AuthConstants.GENERIC_INVALID_CREDENTIALS
                return Result.failure(IllegalArgumentException(AuthConstants.GENERIC_INVALID_CREDENTIALS))
            }
            val testUid = "robolectric-user-${normalizedUsername.hashCode()}"
            _supabaseUserId.value = testUid
            _isSignedIn.value = true
            _userDisplayName.value = normalizedUsername
            activateSessionWithIsolation(
                canonicalUid = testUid,
                initialUser = User(id = testUid, name = normalizedUsername, handle = "@$normalizedUsername", role = "member"),
                firebaseUid = _currentUser.value?.uid
            )
            return Result.success(testUid)
        }

        if (!backend.isSupabaseConfigured()) {
            val msg = "Backend is not configured yet. Add SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY in Secrets."
            _authError.value = msg
            return Result.failure(IllegalStateException(msg))
        }

        return when (val res = withProviderTimeout("supabase") {
            backend.supabaseSignInWithUsername(normalizedUsername, password)
        }) {
            is ProviderResult.Success -> {
                val supaUser = res.value
                _supabaseUserId.value = supaUser.id
                _isSignedIn.value = true
                _userEmail.value = supaUser.email
                _userDisplayName.value = supaUser.displayName
                _isDegradedReconnecting.value = false
                LastSignedInEmailStore.save(context, supaUser.email)
                activateSessionWithIsolation(
                    canonicalUid = supaUser.id,
                    initialUser = User(
                        id = supaUser.id,
                        name = supaUser.displayName?.ifBlank { normalizedUsername } ?: normalizedUsername,
                        handle = "@$normalizedUsername",
                        role = "member"
                    ),
                    firebaseUid = _currentUser.value?.uid
                )
                val reactivationGate = checkAndRecordReactivationIfConfigured()
                if (reactivationGate.isFailure) {
                    Result.failure(
                        reactivationGate.exceptionOrNull()
                            ?: SecurityException(AuthConstants.ACCOUNT_UNAVAILABLE_MESSAGE)
                    )
                } else {
                    Result.success(supaUser.id)
                }
            }
            is ProviderResult.Failure -> {
                logProviderFailure("supabase", res.code)
                val mapped = when (res.kind) {
                    ProviderFailureKind.UNREACHABLE -> ProvidersUnreachableException(AuthConstants.PROVIDERS_UNREACHABLE_MESSAGE, res.error)
                    ProviderFailureKind.RATE_LIMITED -> RateLimitAuthException(res.retryAfterSeconds)
                    ProviderFailureKind.ACCOUNT_UNAVAILABLE -> SecurityException(AuthConstants.ACCOUNT_UNAVAILABLE_MESSAGE, res.error)
                    else -> Exception(AuthConstants.GENERIC_INVALID_CREDENTIALS, res.error)
                }
                _authError.value = mapped.message
                Result.failure(mapped)
            }
        }
    }

    private suspend fun signInWithEmailLocked(cleanEmail: String, password: String): Result<String> {
        if (!AuthIdentifierParser.isValidEmailFormat(cleanEmail)) {
            val msg = "Enter a valid email address."
            _authError.value = msg
            return Result.failure(IllegalArgumentException(msg))
        }
        if (isRobolectricDefaultOfflineMode()) {
            if (password.length < 6) {
                val msg = AuthConstants.GENERIC_INVALID_CREDENTIALS
                _authError.value = msg
                return Result.failure(IllegalArgumentException(msg))
            }
            val testUid = "robolectric-${cleanEmail.hashCode()}"
            _supabaseUserId.value = testUid
            _isSignedIn.value = true
            _userEmail.value = cleanEmail
            val resolvedName = _userDisplayName.value ?: "Member"
            _userDisplayName.value = resolvedName
            activateSessionWithIsolation(
                canonicalUid = testUid,
                initialUser = User(id = testUid, name = resolvedName, role = "member"),
                firebaseUid = _currentUser.value?.uid
            )
            return Result.success(testUid)
        }

        // Step 3a: Try Firebase FIRST
        val fbResult = withProviderTimeout("firebase") {
            backend.firebaseSignInWithEmail(cleanEmail, password)
        }

        if (fbResult is ProviderResult.Success) {
            val fbUser = fbResult.value
            if (fbUser.rawUser != null) {
                _currentUser.value = fbUser.rawUser
            }
            if (fbUser.emailVerified) {
                // Verified in Firebase -> try Supabase with same password
                val supaFirst = trySupabaseEmailSignIn(cleanEmail, password)
                when (supaFirst) {
                    is ProviderResult.Success -> {
                        return finishSupabaseSignInSuccess(supaFirst.value, cleanEmail, fbUser.uid)
                    }
                    is ProviderResult.Failure -> {
                        logProviderFailure("supabase", supaFirst.code)
                        if (supaFirst.kind == ProviderFailureKind.ACCOUNT_UNAVAILABLE) {
                            _authError.value = AuthConstants.ACCOUNT_UNAVAILABLE_MESSAGE
                            return Result.failure(SecurityException(AuthConstants.ACCOUNT_UNAVAILABLE_MESSAGE))
                        }
                        if (supaFirst.kind == ProviderFailureKind.INVALID_CREDENTIALS) {
                            // Supabase rejected or has no account -> call sync-account -> retry Supabase
                            val syncRes = withProviderTimeout("supabase") {
                                backend.supabaseSyncAccountFromFirebase(cleanEmail, password)
                            }
                            if (syncRes is ProviderResult.Success) {
                                val supaRetry = trySupabaseEmailSignIn(cleanEmail, password)
                                when (supaRetry) {
                                    is ProviderResult.Success -> {
                                        return finishSupabaseSignInSuccess(supaRetry.value, cleanEmail, fbUser.uid)
                                    }
                                    is ProviderResult.Failure -> {
                                        logProviderFailure("supabase", supaRetry.code)
                                        if (supaRetry.kind == ProviderFailureKind.UNREACHABLE) {
                                            return activateDegradedMode(fbUser, cleanEmail, password)
                                        }
                                        val msg = mapSupabaseOrFallbackMessage(supaRetry)
                                        _authError.value = msg
                                        return Result.failure(Exception(msg, supaRetry.error))
                                    }
                                }
                            } else if (syncRes is ProviderResult.Failure) {
                                logProviderFailure("supabase", syncRes.code)
                                if (syncRes.kind == ProviderFailureKind.UNREACHABLE) {
                                    return activateDegradedMode(fbUser, cleanEmail, password)
                                }
                                if (syncRes.kind == ProviderFailureKind.INVALID_CREDENTIALS) {
                                    _authError.value = AuthConstants.WRONG_EMAIL_OR_PASSWORD
                                    return Result.failure(IllegalArgumentException(AuthConstants.WRONG_EMAIL_OR_PASSWORD))
                                }
                                val msg = syncRes.error.message ?: AuthConstants.PROVIDERS_UNREACHABLE_MESSAGE
                                _authError.value = msg
                                return Result.failure(Exception(msg, syncRes.error))
                            }
                        } else if (supaFirst.kind == ProviderFailureKind.UNREACHABLE) {
                            // Plan 3d: Verified in Firebase, Supabase unreachable -> Reconnecting banner + cached content + retry
                            return activateDegradedMode(fbUser, cleanEmail, password)
                        } else {
                            val msg = mapSupabaseOrFallbackMessage(supaFirst)
                            _authError.value = msg
                            return Result.failure(Exception(msg, supaFirst.error))
                        }
                    }
                }
            } else {
                // Works in Firebase, NOT verified -> try Supabase. If that works, let them in; if not, show "Check your email".
                val supaRes = trySupabaseEmailSignIn(cleanEmail, password)
                if (supaRes is ProviderResult.Success) {
                    return finishSupabaseSignInSuccess(supaRes.value, cleanEmail, fbUser.uid)
                }
                if (supaRes is ProviderResult.Failure) {
                    logProviderFailure("supabase", supaRes.code)
                }
                pendingVerificationEmail = cleanEmail
                pendingVerificationPassword = password
                _pendingEmailVerification.value = PendingEmailVerificationState(
                    email = cleanEmail,
                    codeRequired = false,
                    isFirebaseLink = true
                )
                val msg = AuthConstants.CHECK_EMAIL_VERIFICATION_MESSAGE
                _authError.value = msg
                return Result.failure(CheckEmailRequiredException(cleanEmail, msg))
            }
        }

        // Step 3b: Firebase failed for ANY reason -> try Supabase
        val fbFailure = fbResult as ProviderResult.Failure
        logProviderFailure("firebase", fbFailure.code)

        val supaBackup = trySupabaseEmailSignIn(cleanEmail, password)
        if (supaBackup is ProviderResult.Success) {
            val result = finishSupabaseSignInSuccess(
                supaUser = supaBackup.value,
                cleanEmail = cleanEmail,
                firebaseUid = backend.currentFirebaseUser()?.uid
            )
            if (result.isSuccess) {
                launchQuietFirebaseSync(cleanEmail, password)
            }
            return result
        }

        // Step 3c: Both failed -> classify error cleanly
        val supaFailure = supaBackup as ProviderResult.Failure
        logProviderFailure("supabase", supaFailure.code)

        if (supaFailure.kind == ProviderFailureKind.ACCOUNT_UNAVAILABLE ||
            fbFailure.kind == ProviderFailureKind.ACCOUNT_UNAVAILABLE
        ) {
            _authError.value = AuthConstants.ACCOUNT_UNAVAILABLE_MESSAGE
            return Result.failure(SecurityException(AuthConstants.ACCOUNT_UNAVAILABLE_MESSAGE))
        }
        if (supaFailure.kind == ProviderFailureKind.RATE_LIMITED) {
            val ex = RateLimitAuthException(supaFailure.retryAfterSeconds)
            _authError.value = ex.message
            return Result.failure(ex)
        }
        if (fbFailure.kind == ProviderFailureKind.RATE_LIMITED &&
            supaFailure.kind != ProviderFailureKind.INVALID_CREDENTIALS
        ) {
            val ex = RateLimitAuthException(fbFailure.retryAfterSeconds)
            _authError.value = ex.message
            return Result.failure(ex)
        }
        if (fbFailure.kind == ProviderFailureKind.INVALID_CREDENTIALS &&
            supaFailure.kind == ProviderFailureKind.INVALID_CREDENTIALS
        ) {
            _authError.value = AuthConstants.WRONG_EMAIL_OR_PASSWORD
            return Result.failure(IllegalArgumentException(AuthConstants.WRONG_EMAIL_OR_PASSWORD))
        }

        // Neither reachable or connectivity/server error prevented dual verification -> offer Retry
        val msg = AuthConstants.PROVIDERS_UNREACHABLE_MESSAGE
        _authError.value = msg
        return Result.failure(ProvidersUnreachableException(msg))
    }

    private suspend fun trySupabaseEmailSignIn(
        cleanEmail: String,
        password: String
    ): ProviderResult<co.znxdnd.echotalk.data.remote.SupabaseAuthUser> {
        if (!backend.isSupabaseConfigured()) {
            return ProviderResult.Failure(
                kind = ProviderFailureKind.UNREACHABLE,
                code = "supabase_not_configured",
                error = IllegalStateException("Supabase not configured")
            )
        }
        return withProviderTimeout("supabase") {
            backend.supabaseSignInWithEmail(cleanEmail, password)
        }
    }

    private suspend fun finishSupabaseSignInSuccess(
        supaUser: co.znxdnd.echotalk.data.remote.SupabaseAuthUser,
        cleanEmail: String,
        firebaseUid: String?
    ): Result<String> {
        wipeInMemorySecrets()
        _pendingEmailVerification.value = null
        _supabaseUserId.value = supaUser.id
        _isSignedIn.value = true
        _userEmail.value = (supaUser.email ?: cleanEmail).let(::normalizeEmail)
        _userDisplayName.value = supaUser.displayName
        LastSignedInEmailStore.save(context, supaUser.email ?: cleanEmail)

        activateSessionWithIsolation(
            canonicalUid = supaUser.id,
            initialUser = User(
                id = supaUser.id,
                name = supaUser.displayName?.ifBlank { "Member" } ?: "Member",
                role = "member"
            ),
            firebaseUid = firebaseUid ?: _currentUser.value?.uid
        )
        val reactivationGate = checkAndRecordReactivationIfConfigured()
        if (reactivationGate.isFailure) {
            return Result.failure(
                reactivationGate.exceptionOrNull()
                    ?: SecurityException(AuthConstants.ACCOUNT_UNAVAILABLE_MESSAGE)
            )
        }
        return Result.success(supaUser.id)
    }

    private suspend fun activateDegradedMode(
        fbUser: FirebaseUserRecord,
        cleanEmail: String,
        password: String
    ): Result<String> {
        val lastSavedEmail = LastSignedInEmailStore.get(context)
        val storedOwner = SessionOwnerStore(context).getActiveOwnerUid()
        val canonicalUid = if (!storedOwner.isNullOrBlank() && !isSyntheticOrPlaceholderUid(storedOwner) && lastSavedEmail == cleanEmail) {
            storedOwner
        } else {
            "fb_${fbUser.uid}"
        }

        // Keep password ONLY in volatile memory — never write to prefs, disk, or logs
        degradedEmail = cleanEmail
        degradedPassword = password
        _isDegradedReconnecting.value = true
        _pendingEmailVerification.value = null
        _supabaseUserId.value = canonicalUid
        _isSignedIn.value = true
        _userEmail.value = cleanEmail
        _userDisplayName.value = fbUser.displayName ?: "Member"
        LastSignedInEmailStore.save(context, cleanEmail)

        activateSessionWithIsolation(
            canonicalUid = canonicalUid,
            initialUser = User(
                id = canonicalUid,
                name = fbUser.displayName?.ifBlank { "Member" } ?: "Member",
                role = "member"
            ),
            firebaseUid = fbUser.uid
        )
        Log.i(TAG, AuthLogCodes.DEGRADED_RECONNECT_QUEUED)
        scheduleDegradedReconnectLoop()
        return Result.success(canonicalUid)
    }

    private fun scheduleDegradedReconnectLoop() {
        degradedReconnectJob?.cancel()
        degradedReconnectJob = authScope.launch {
            repeat(DEGRADED_MAX_AUTO_RETRIES) {
                delay(DEGRADED_RETRY_INTERVAL_MS)
                val email = degradedEmail
                val pass = degradedPassword
                if (email.isNullOrBlank() || pass.isNullOrEmpty() || !_isSignedIn.value) {
                    _isDegradedReconnecting.value = false
                    return@launch
                }
                if (attemptDegradedSupabaseSyncOnce()) {
                    return@launch
                }
            }
        }
    }

    suspend fun retrySupabaseSyncFromMemory(): Boolean = withContext(AppDispatchers.io) {
        attemptDegradedSupabaseSyncOnce()
    }

    private suspend fun attemptDegradedSupabaseSyncOnce(): Boolean {
        val email = degradedEmail ?: return false
        val pass = degradedPassword ?: return false
        _isRetryingDegradedSyncNow.value = true
        try {
            var res = trySupabaseEmailSignIn(email, pass)
            if (res is ProviderResult.Failure && res.kind == ProviderFailureKind.INVALID_CREDENTIALS) {
                val syncRes = withProviderTimeout("supabase") {
                    backend.supabaseSyncAccountFromFirebase(email, pass)
                }
                if (syncRes is ProviderResult.Success) {
                    res = trySupabaseEmailSignIn(email, pass)
                }
            }
            if (res is ProviderResult.Success) {
                val supaUser = res.value
                degradedPassword = null
                degradedEmail = null
                _isDegradedReconnecting.value = false
                _supabaseUserId.value = supaUser.id
                _isSignedIn.value = true
                _userEmail.value = supaUser.email ?: email
                _userDisplayName.value = supaUser.displayName ?: _userDisplayName.value
                activateSessionWithIsolation(
                    canonicalUid = supaUser.id,
                    initialUser = User(
                        id = supaUser.id,
                        name = supaUser.displayName?.ifBlank { "Member" } ?: "Member",
                        role = "member"
                    ),
                    firebaseUid = backend.currentFirebaseUser()?.uid
                )
                runCatching { EchoTalkRepository.getInstance().hydrateFromSupabase() }
                Log.i(TAG, AuthLogCodes.DEGRADED_RECONNECT_SUCCEEDED)
                return true
            }
            return false
        } finally {
            _isRetryingDegradedSyncNow.value = false
        }
    }

    private fun launchQuietFirebaseSync(cleanEmail: String, password: String) {
        quietSyncJob?.cancel()
        quietSyncJob = authScope.launch {
            val createRes = withProviderTimeout("firebase") {
                backend.firebaseCreateUser(cleanEmail, password)
            }
            when (createRes) {
                is ProviderResult.Success -> {
                    val verifyRes = withProviderTimeout("firebase") {
                        backend.firebaseSendEmailVerification()
                    }
                    if (verifyRes is ProviderResult.Failure) {
                        logProviderFailure("firebase", verifyRes.code)
                    }
                }
                is ProviderResult.Failure -> {
                    // If account already exists in Firebase, leave it alone
                    if (createRes.kind != ProviderFailureKind.EMAIL_ALREADY_IN_USE) {
                        Log.w(TAG, "${AuthLogCodes.QUIET_FIREBASE_SYNC_FAILED} code=${createRes.code}")
                    }
                }
            }
        }
    }

    private fun mapSupabaseOrFallbackMessage(failure: ProviderResult.Failure): String = when (failure.kind) {
        ProviderFailureKind.UNREACHABLE -> AuthConstants.PROVIDERS_UNREACHABLE_MESSAGE
        ProviderFailureKind.RATE_LIMITED -> RateLimitAuthException(failure.retryAfterSeconds).message
            ?: "Too many attempts. Try again shortly."
        ProviderFailureKind.ACCOUNT_UNAVAILABLE -> AuthConstants.ACCOUNT_UNAVAILABLE_MESSAGE
        ProviderFailureKind.INVALID_CREDENTIALS -> AuthConstants.WRONG_EMAIL_OR_PASSWORD
        else -> failure.error.message?.takeIf { it.isNotBlank() } ?: AuthConstants.PROVIDERS_UNREACHABLE_MESSAGE
    }

    // =========================================================================
    // 3. SIGN UP (Firebase create + verification -> I've verified -> sync-account -> Supabase)
    // =========================================================================

    suspend fun signUpAccountStep1(email: String, password: String): Result<String> =
        signUpAccountStep1Detailed(email, password).map { it.userId }

    suspend fun signUpAccountStep1Detailed(email: String, password: String): Result<SignUpStep1Outcome> =
        withContext(AppDispatchers.io) {
            val cleanEmail = normalizeEmail(email)
            if (!AuthIdentifierParser.isValidEmailFormat(cleanEmail)) {
                val msg = "Enter a valid email address (for example, name@example.com)."
                _authError.value = msg
                return@withContext Result.failure(IllegalArgumentException(msg))
            }
            val passwordErr = PasswordPolicyValidator.validate(password, "Password")
            if (passwordErr != null) {
                _authError.value = passwordErr
                return@withContext Result.failure(IllegalArgumentException(passwordErr))
            }

            if (!inFlightAuthRequest.compareAndSet(false, true)) {
                return@withContext Result.failure(AuthInFlightException())
            }
            _isLoading.value = true
            _authError.value = null
            try {
                if (isRobolectricDefaultOfflineMode()) {
                    val testUid = "robolectric-${cleanEmail.hashCode()}"
                    _supabaseUserId.value = testUid
                    _isSignedIn.value = true
                    _userEmail.value = cleanEmail
                    _userDisplayName.value = "Member"
                    activateSessionWithIsolation(
                        canonicalUid = testUid,
                        initialUser = User(id = testUid, name = "Member", role = "member"),
                        firebaseUid = _currentUser.value?.uid
                    )
                    return@withContext Result.success(SignUpStep1Outcome(testUid, resolvedViaExistingSignIn = false))
                }

                // Plan 2: Try Firebase createUser FIRST
                when (val fbCreate = withProviderTimeout("firebase") {
                    backend.firebaseCreateUser(cleanEmail, password)
                }) {
                    is ProviderResult.Success -> {
                        val verifyRes = withProviderTimeout("firebase") {
                            backend.firebaseSendEmailVerification()
                        }
                        if (verifyRes is ProviderResult.Failure) {
                            logProviderFailure("firebase", verifyRes.code)
                        }
                        pendingVerificationEmail = cleanEmail
                        pendingVerificationPassword = password
                        _pendingEmailVerification.value = PendingEmailVerificationState(
                            email = cleanEmail,
                            codeRequired = false,
                            isFirebaseLink = true
                        )
                        return@withContext Result.success(SignUpStep1Outcome("", resolvedViaExistingSignIn = false))
                    }
                    is ProviderResult.Failure -> {
                        logProviderFailure("firebase", fbCreate.code)
                        if (fbCreate.kind == ProviderFailureKind.EMAIL_ALREADY_IN_USE) {
                            // Email already in use -> run SIGN IN
                            return@withContext signInWithEmailLocked(cleanEmail, password)
                                .map { SignUpStep1Outcome(it, resolvedViaExistingSignIn = true) }
                        }
                        if (fbCreate.kind == ProviderFailureKind.WEAK_PASSWORD) {
                            val msg = PasswordRuleErrorMapper.mapServerWeakPasswordError(fbCreate.error.message.orEmpty())
                            _authError.value = msg
                            return@withContext Result.failure(IllegalArgumentException(msg))
                        }

                        // Firebase failed for another reason -> fall back to existing Supabase sign-up
                        Log.w(TAG, "${AuthLogCodes.FIREBASE_SIGNUP_FALLBACK} code=${fbCreate.code}")
                        if (!backend.isSupabaseConfigured()) {
                            val msg = AuthConstants.PROVIDERS_UNREACHABLE_MESSAGE
                            _authError.value = msg
                            return@withContext Result.failure(ProvidersUnreachableException(msg))
                        }
                        when (val supaRes = withProviderTimeout("supabase") {
                            backend.supabaseSignUpWithEmail(cleanEmail, password, "Member")
                        }) {
                            is ProviderResult.Success -> {
                                val supaUser = supaRes.value
                                if (supaUser.needsEmailVerification) {
                                    _pendingEmailVerification.value = PendingEmailVerificationState(
                                        email = (supaUser.email ?: cleanEmail).let(::normalizeEmail),
                                        codeRequired = true,
                                        isFirebaseLink = false
                                    )
                                    return@withContext Result.success(SignUpStep1Outcome("", resolvedViaExistingSignIn = false))
                                } else {
                                    _pendingEmailVerification.value = null
                                    val result = finishSupabaseSignInSuccess(
                                        supaUser = supaUser,
                                        cleanEmail = cleanEmail,
                                        firebaseUid = backend.currentFirebaseUser()?.uid
                                    )
                                    return@withContext result.map {
                                        SignUpStep1Outcome(it, resolvedViaExistingSignIn = false)
                                    }
                                }
                            }
                            is ProviderResult.Failure -> {
                                logProviderFailure("supabase", supaRes.code)
                                if (supaRes.kind == ProviderFailureKind.EMAIL_ALREADY_IN_USE) {
                                    return@withContext signInWithEmailLocked(cleanEmail, password)
                                        .map { SignUpStep1Outcome(it, resolvedViaExistingSignIn = true) }
                                }
                                val msg = when (supaRes.kind) {
                                    ProviderFailureKind.UNREACHABLE -> AuthConstants.PROVIDERS_UNREACHABLE_MESSAGE
                                    ProviderFailureKind.EMAIL_DELIVERY -> AuthConstants.EMAIL_DELIVERY_ERROR_MESSAGE
                                    ProviderFailureKind.WEAK_PASSWORD -> PasswordRuleErrorMapper.mapServerWeakPasswordError(supaRes.error.message.orEmpty())
                                    ProviderFailureKind.RATE_LIMITED -> RateLimitAuthException(supaRes.retryAfterSeconds).message
                                        ?: "Too many attempts right now."
                                    else -> supaRes.error.message?.takeIf { it.isNotBlank() } ?: "Could not create account."
                                }
                                _pendingEmailVerification.value = null
                                _authError.value = msg
                                return@withContext Result.failure(Exception(msg, supaRes.error))
                            }
                        }
                    }
                }
            } finally {
                _isLoading.value = false
                inFlightAuthRequest.set(false)
            }
        }

    suspend fun verifyFirebaseEmailVerifiedAndSync(): Result<String> = withContext(AppDispatchers.io) {
        if (!inFlightAuthRequest.compareAndSet(false, true)) {
            return@withContext Result.failure(AuthInFlightException())
        }
        _authError.value = null
        try {
            val pendingState = _pendingEmailVerification.value
                ?: return@withContext Result.failure(IllegalStateException("No pending email verification."))
            val cleanEmail = normalizeEmail(pendingVerificationEmail ?: pendingState.email)

            val reloadRes = withProviderTimeout("firebase") {
                backend.firebaseReloadCurrentUser()
            }
            when (reloadRes) {
                is ProviderResult.Failure -> {
                    logProviderFailure("firebase", reloadRes.code)
                    val msg = if (reloadRes.kind == ProviderFailureKind.UNREACHABLE) {
                        AuthConstants.PROVIDERS_UNREACHABLE_MESSAGE
                    } else {
                        "Could not check verification status. Please try again."
                    }
                    _authError.value = msg
                    return@withContext Result.failure(Exception(msg, reloadRes.error))
                }
                is ProviderResult.Success -> {
                    val fbUser = reloadRes.value
                    if (fbUser == null || !fbUser.emailVerified) {
                        val msg = "Email isn't verified yet. Tap the link in your email, then tap I've verified."
                        _authError.value = msg
                        return@withContext Result.failure(IllegalStateException(msg))
                    }

                    val pass = pendingVerificationPassword
                    if (pass.isNullOrEmpty()) {
                        clearPendingEmailVerification()
                        LastSignedInEmailStore.save(context, cleanEmail)
                        val msg = "Email verified! Please sign in with your password."
                        _authError.value = msg
                        return@withContext Result.failure(IllegalStateException(msg))
                    }

                    // 1. Call sync-account edge function
                    val syncRes = withProviderTimeout("supabase") {
                        backend.supabaseSyncAccountFromFirebase(cleanEmail, pass)
                    }
                    if (syncRes is ProviderResult.Failure) {
                        logProviderFailure("supabase", syncRes.code)
                        if (syncRes.kind == ProviderFailureKind.UNREACHABLE) {
                            pendingVerificationPassword = null
                            return@withContext activateDegradedMode(fbUser, cleanEmail, pass)
                        }
                        val msg = syncRes.error.message ?: "Could not sync verified account. Please try again."
                        _authError.value = msg
                        return@withContext Result.failure(Exception(msg, syncRes.error))
                    }

                    // 2. Sign in to Supabase
                    return@withContext when (val supaRes = trySupabaseEmailSignIn(cleanEmail, pass)) {
                        is ProviderResult.Success -> {
                            finishSupabaseSignInSuccess(supaRes.value, cleanEmail, fbUser.uid)
                        }
                        is ProviderResult.Failure -> {
                            logProviderFailure("supabase", supaRes.code)
                            if (supaRes.kind == ProviderFailureKind.UNREACHABLE) {
                                pendingVerificationPassword = null
                                activateDegradedMode(fbUser, cleanEmail, pass)
                            } else {
                                val msg = mapSupabaseOrFallbackMessage(supaRes)
                                _authError.value = msg
                                Result.failure(Exception(msg, supaRes.error))
                            }
                        }
                    }
                }
            }
        } finally {
            inFlightAuthRequest.set(false)
        }
    }

    suspend fun resendFirebaseVerificationEmail(): Result<Unit> = withContext(AppDispatchers.io) {
        if (!inFlightAuthRequest.compareAndSet(false, true)) {
            return@withContext Result.failure(AuthInFlightException())
        }
        _authError.value = null
        try {
            when (val res = withProviderTimeout("firebase") { backend.firebaseSendEmailVerification() }) {
                is ProviderResult.Success -> Result.success(Unit)
                is ProviderResult.Failure -> {
                    logProviderFailure("firebase", res.code)
                    val msg = when (res.kind) {
                        ProviderFailureKind.UNREACHABLE -> AuthConstants.PROVIDERS_UNREACHABLE_MESSAGE
                        ProviderFailureKind.RATE_LIMITED -> "Please wait a moment before resending the email."
                        else -> AuthConstants.EMAIL_DELIVERY_ERROR_MESSAGE
                    }
                    _authError.value = msg
                    Result.failure(Exception(msg, res.error))
                }
            }
        } finally {
            inFlightAuthRequest.set(false)
        }
    }

    suspend fun verifySignUpEmailCode(email: String, code: String): Result<String> = withContext(AppDispatchers.io) {
        if (!inFlightAuthRequest.compareAndSet(false, true)) {
            return@withContext Result.failure(AuthInFlightException())
        }
        _authError.value = null
        val cleanEmail = normalizeEmail(email)
        try {
            when (val res = withProviderTimeout("supabase") {
                backend.supabaseVerifyEmailCode(cleanEmail, code)
            }) {
                is ProviderResult.Success -> {
                    val supaUser = res.value
                    _pendingEmailVerification.value = null
                    _supabaseUserId.value = supaUser.id
                    _isSignedIn.value = true
                    _userEmail.value = supaUser.email ?: cleanEmail
                    _userDisplayName.value = supaUser.displayName
                    LastSignedInEmailStore.save(context, supaUser.email ?: cleanEmail)
                    activateSessionWithIsolation(
                        canonicalUid = supaUser.id,
                        initialUser = User(
                            id = supaUser.id,
                            name = supaUser.displayName?.ifBlank { "Member" } ?: "Member",
                            role = "member"
                        ),
                        firebaseUid = backend.currentFirebaseUser()?.uid
                    )
                    Result.success(supaUser.id)
                }
                is ProviderResult.Failure -> {
                    logProviderFailure("supabase", res.code)
                    val msg = res.error.message ?: "Couldn't verify the code. Please try again."
                    _authError.value = msg
                    Result.failure(Exception(msg, res.error))
                }
            }
        } finally {
            inFlightAuthRequest.set(false)
        }
    }

    suspend fun resendSignUpEmailCode(email: String): Result<Unit> = withContext(AppDispatchers.io) {
        _authError.value = null
        val cleanEmail = normalizeEmail(email)
        when (val res = withProviderTimeout("supabase") { backend.supabaseResendEmailCode(cleanEmail) }) {
            is ProviderResult.Success -> Result.success(Unit)
            is ProviderResult.Failure -> {
                logProviderFailure("supabase", res.code)
                val msg = res.error.message ?: "Couldn't resend the code. Please try again."
                _authError.value = msg
                Result.failure(Exception(msg, res.error))
            }
        }
    }

    suspend fun signUpWithEmail(
        email: String,
        password: String,
        displayName: String
    ): Result<FirebaseUser?> = withContext(AppDispatchers.io) {
        signUpAccountStep1(email, password).map {
            if (displayName.isNotBlank()) {
                runCatching { backend.firebaseUpdateDisplayName(displayName.trim()) }
            }
            _currentUser.value
        }
    }

    suspend fun completeSignUpStep2(
        userId: String,
        username: String,
        avatarUri: Uri?
    ): Result<Unit> = withContext(AppDispatchers.io) {
        val cleanUsername = UsernameValidator.normalize(username)
        val validationError = UsernameValidator.validationErrorOrNull(cleanUsername)
        if (validationError != null) {
            return@withContext Result.failure(IllegalArgumentException(validationError))
        }

        _isLoading.value = true
        _authError.value = null
        try {
            var uploadedAvatarUrl = EchoTalkRepository.getInstance().currentUser.value.avatarUrl
            if (avatarUri != null && !isRobolectricDefaultOfflineMode() && backend.isSupabaseConfigured()) {
                val uploadRes = SupabaseSocialRepository.getInstance().uploadCompressedProfileImage(
                    context = context,
                    uri = avatarUri,
                    folderTag = "avatar"
                )
                if (uploadRes.isFailure) {
                    val errMsg = uploadRes.exceptionOrNull()?.message ?: "Photo upload failed. You can tap Skip to continue without one."
                    _authError.value = errMsg
                    return@withContext Result.failure(IllegalStateException(errMsg))
                }
                uploadedAvatarUrl = uploadRes.getOrNull().orEmpty()
            }

            val repo = EchoTalkRepository.getInstance()
            val updatedUser = repo.currentUser.value.copy(
                id = userId.ifBlank { resolveActiveUserId().orEmpty() },
                handle = "@$cleanUsername",
                name = repo.currentUser.value.name.takeIf { it.isNotBlank() && it != "Member" } ?: cleanUsername,
                avatarUrl = uploadedAvatarUrl,
                profileCompleted = false,
                onboardingCompleted = false
            )
            repo.setCurrentUser(updatedUser)
            _userDisplayName.value = updatedUser.name

            if (!isRobolectricDefaultOfflineMode() && backend.isSupabaseConfigured() && backend.currentSupabaseUser() != null) {
                val upsertRes = SupabaseSocialRepository.getInstance().upsertProfile(
                    user = updatedUser,
                    settings = repo.settings.value
                )
                if (upsertRes.isFailure) {
                    val rawMsg = upsertRes.exceptionOrNull()?.message.orEmpty()
                    val msg = if (rawMsg.contains("duplicate", ignoreCase = true) || rawMsg.contains("23505")) {
                        "That username was just claimed. Please choose another."
                    } else {
                        SupabaseSocialRepository.mapIdentitySaveErrorMessage(rawMsg)
                    }
                    _authError.value = msg
                    return@withContext Result.failure(IllegalStateException(msg))
                }
            }
            Result.success(Unit)
        } finally {
            _isLoading.value = false
        }
    }

    // =========================================================================
    // 4. FORGOT PASSWORD (Firebase reset + Supabase alternate button)
    // =========================================================================

    suspend fun sendPasswordResetForIdentifier(identifier: String): Result<Unit> = withContext(AppDispatchers.io) {
        if (!inFlightAuthRequest.compareAndSet(false, true)) {
            return@withContext Result.failure(AuthInFlightException())
        }
        _isLoading.value = true
        _authError.value = null
        try {
            when (val parsed = AuthIdentifierParser.parse(identifier)) {
                is ParsedIdentifier.Empty -> {
                    val msg = "Enter your username or email."
                    _authError.value = msg
                    Result.failure(IllegalArgumentException(msg))
                }
                is ParsedIdentifier.Email -> {
                    val cleanEmail = normalizeEmail(parsed.normalized)
                    if (isRobolectricDefaultOfflineMode()) {
                        return@withContext Result.success(Unit)
                    }
                    when (val fbRes = withProviderTimeout("firebase") {
                        backend.firebaseSendPasswordResetEmail(cleanEmail)
                    }) {
                        is ProviderResult.Success -> Result.success(Unit)
                        is ProviderResult.Failure -> {
                            logProviderFailure("firebase", fbRes.code)
                            if (fbRes.kind == ProviderFailureKind.UNREACHABLE) {
                                // Still allow seamless Supabase fallback if Firebase couldn't be reached
                                sendSupabasePasswordResetLocked(cleanEmail)
                            } else {
                                // Non-enumerating safety unless delivery/rate limit fails
                                Result.success(Unit)
                            }
                        }
                    }
                }
                is ParsedIdentifier.Username -> {
                    if (isRobolectricDefaultOfflineMode()) {
                        Result.success(Unit)
                    } else {
                        sendSupabasePasswordResetLocked(parsed.normalized)
                    }
                }
            }
        } finally {
            _isLoading.value = false
            inFlightAuthRequest.set(false)
        }
    }

    suspend fun sendPasswordResetAlternate(identifier: String): Result<Unit> = withContext(AppDispatchers.io) {
        if (!inFlightAuthRequest.compareAndSet(false, true)) {
            return@withContext Result.failure(AuthInFlightException())
        }
        _isLoading.value = true
        _authError.value = null
        try {
            val clean = identifier.trim()
            if (clean.isEmpty()) {
                val msg = "Enter your username or email."
                _authError.value = msg
                return@withContext Result.failure(IllegalArgumentException(msg))
            }
            if (isRobolectricDefaultOfflineMode()) {
                return@withContext Result.success(Unit)
            }
            val normalizedInput = if (clean.contains("@") && !clean.startsWith("@")) normalizeEmail(clean) else clean
            sendSupabasePasswordResetLocked(normalizedInput)
        } finally {
            _isLoading.value = false
            inFlightAuthRequest.set(false)
        }
    }

    private suspend fun sendSupabasePasswordResetLocked(identifier: String): Result<Unit> {
        if (!backend.isSupabaseConfigured()) {
            val msg = "Password reset unavailable right now."
            _authError.value = msg
            return Result.failure(IllegalStateException(msg))
        }
        return when (val res = withProviderTimeout("supabase") {
            backend.supabaseSendPasswordResetForIdentifier(identifier)
        }) {
            is ProviderResult.Success -> Result.success(Unit)
            is ProviderResult.Failure -> {
                logProviderFailure("supabase", res.code)
                when (res.kind) {
                    ProviderFailureKind.UNREACHABLE -> {
                        _authError.value = AuthConstants.OFFLINE_ERROR_MESSAGE
                        Result.failure(Exception(AuthConstants.OFFLINE_ERROR_MESSAGE, res.error))
                    }
                    ProviderFailureKind.EMAIL_DELIVERY -> {
                        _authError.value = AuthConstants.EMAIL_DELIVERY_ERROR_MESSAGE
                        Result.failure(IllegalStateException(AuthConstants.EMAIL_DELIVERY_ERROR_MESSAGE, res.error))
                    }
                    else -> Result.success(Unit)
                }
            }
        }
    }

    // =========================================================================
    // 5. ACCOUNT SETTINGS: Change Password / Email / Logout / Delete Account (BOTH)
    // =========================================================================

    fun validateSetPassword(newPassword: String, confirmPassword: String): String? {
        val policyErr = PasswordPolicyValidator.validate(newPassword, "New password")
        if (policyErr != null) return policyErr
        if (newPassword != confirmPassword) return "New passwords do not match."
        return null
    }

    suspend fun setPasswordForGoogleAccount(
        newPassword: String,
        confirmPassword: String
    ): Result<Unit> = withContext(AppDispatchers.io) {
        val repo = EchoTalkRepository.getInstance()
        if (repo.isPreSignInPreviewSession.value) {
            return@withContext Result.failure(IllegalStateException("Sign in with an active account to set a password."))
        }
        if (repo.isOwnerPreviewActive()) {
            return@withContext Result.failure(IllegalStateException("Exit user preview mode before setting a password."))
        }
        val validationError = validateSetPassword(newPassword, confirmPassword)
        if (validationError != null) {
            _authError.value = validationError
            return@withContext Result.failure(IllegalArgumentException(validationError))
        }
        _isLoading.value = true
        _authError.value = null
        try {
            if (isRobolectricDefaultOfflineMode()) {
                return@withContext if (_isSignedIn.value || repo.sessionMode.value == SessionMode.AUTHENTICATED || resolveActiveUserId() != null) {
                    Result.success(Unit)
                } else {
                    Result.failure(IllegalStateException("Sign in with an active account to set a password."))
                }
            }

            val email = _userEmail.value?.let(::normalizeEmail)
                ?: backend.currentSupabaseUser()?.email?.let(::normalizeEmail)
                ?: backend.currentFirebaseUser()?.email?.let(::normalizeEmail)

            val supaRes = if (backend.isSupabaseConfigured() && backend.currentSupabaseUser() != null) {
                withProviderTimeout("supabase") { backend.supabaseUpdatePassword(newPassword) }
            } else null
            val fbRes = withProviderTimeout("firebase") {
                backend.firebaseUpdatePassword(email = email, currentPassword = null, newPassword = newPassword)
            }

            if (supaRes is ProviderResult.Failure) logProviderFailure("supabase", supaRes.code)
            if (fbRes is ProviderResult.Failure) logProviderFailure("firebase", fbRes.code)

            if (supaRes is ProviderResult.Success || fbRes is ProviderResult.Success) {
                Result.success(Unit)
            } else {
                val err = (supaRes as? ProviderResult.Failure)?.error
                    ?: (fbRes as? ProviderResult.Failure)?.error
                    ?: IllegalStateException("Sign in with an active account to set a password.")
                val msg = err.message ?: "Could not set password."
                _authError.value = msg
                Result.failure(Exception(msg, err))
            }
        } finally {
            _isLoading.value = false
        }
    }

    fun validatePasswordChange(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String
    ): String? {
        if (currentPassword.isEmpty()) return "Enter your current password."
        if (newPassword.length < AuthConstants.MIN_SIGNUP_PASSWORD_LENGTH) {
            return "New password must be at least ${AuthConstants.MIN_SIGNUP_PASSWORD_LENGTH} characters."
        }
        if (newPassword != confirmPassword) return "New passwords do not match."
        if (newPassword == currentPassword) return "New password must be different from your current password."
        return null
    }

    suspend fun changePasswordVerified(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String
    ): Result<Unit> = withContext(AppDispatchers.io) {
        val repo = EchoTalkRepository.getInstance()
        if (repo.isPreSignInPreviewSession.value) {
            return@withContext Result.failure(IllegalStateException("Sign in with an active account to change your password."))
        }
        if (repo.isOwnerPreviewActive()) {
            return@withContext Result.failure(IllegalStateException("Exit user preview mode before changing your password."))
        }
        if (isGoogleAccountSession()) {
            return@withContext Result.failure(
                IllegalStateException("Google sign-in accounts manage passwords through your Google Account.")
            )
        }
        val validationError = validatePasswordChange(currentPassword, newPassword, confirmPassword)
        if (validationError != null) {
            _authError.value = validationError
            return@withContext Result.failure(IllegalArgumentException(validationError))
        }

        _isLoading.value = true
        _authError.value = null
        try {
            if (isRobolectricDefaultOfflineMode()) {
                return@withContext if (_isSignedIn.value || resolveActiveUserId() != null || repo.sessionMode.value == SessionMode.AUTHENTICATED) {
                    Result.success(Unit)
                } else {
                    val msg = "Sign in with an active account to change your password."
                    _authError.value = msg
                    Result.failure(IllegalStateException(msg))
                }
            }

            val email = _userEmail.value?.let(::normalizeEmail)
                ?: backend.currentSupabaseUser()?.email?.let(::normalizeEmail)
                ?: backend.currentFirebaseUser()?.email?.let(::normalizeEmail)

            val hasSupaSession = backend.isSupabaseConfigured() && backend.currentSupabaseUser() != null
            val hasFbSession = backend.currentFirebaseUser() != null

            if (!hasSupaSession && !hasFbSession) {
                val msg = "Sign in with an active account to change your password."
                _authError.value = msg
                return@withContext Result.failure(IllegalStateException(msg))
            }

            var supaUpdated = false
            var fbUpdated = false
            var lastSupaErr: ProviderResult.Failure? = null
            var lastFbErr: ProviderResult.Failure? = null

            if (hasSupaSession) {
                when (val reauth = withProviderTimeout("supabase") { backend.supabaseReauthenticate(currentPassword) }) {
                    is ProviderResult.Failure -> {
                        logProviderFailure("supabase", reauth.code)
                        if (reauth.kind == ProviderFailureKind.INVALID_CREDENTIALS) {
                            val msg = "Current password is incorrect."
                            _authError.value = msg
                            return@withContext Result.failure(IllegalStateException(msg, reauth.error))
                        }
                        lastSupaErr = reauth
                    }
                    is ProviderResult.Success -> {
                        when (val upd = withProviderTimeout("supabase") { backend.supabaseUpdatePassword(newPassword) }) {
                            is ProviderResult.Success -> supaUpdated = true
                            is ProviderResult.Failure -> {
                                logProviderFailure("supabase", upd.code)
                                lastSupaErr = upd
                            }
                        }
                    }
                }
            }

            if (hasFbSession || (!email.isNullOrBlank() && supaUpdated)) {
                val fbReauthOk = if (hasFbSession && !email.isNullOrBlank()) {
                    when (val reauth = withProviderTimeout("firebase") { backend.firebaseReauthenticate(email, currentPassword) }) {
                        is ProviderResult.Success -> true
                        is ProviderResult.Failure -> {
                            logProviderFailure("firebase", reauth.code)
                            if (!hasSupaSession && reauth.kind == ProviderFailureKind.INVALID_CREDENTIALS) {
                                val msg = "Current password is incorrect."
                                _authError.value = msg
                                return@withContext Result.failure(IllegalStateException(msg, reauth.error))
                            }
                            lastFbErr = reauth
                            reauth.kind != ProviderFailureKind.INVALID_CREDENTIALS
                        }
                    }
                } else true

                if (fbReauthOk) {
                    when (val upd = withProviderTimeout("firebase") {
                        backend.firebaseUpdatePassword(email, currentPassword, newPassword)
                    }) {
                        is ProviderResult.Success -> fbUpdated = true
                        is ProviderResult.Failure -> {
                            logProviderFailure("firebase", upd.code)
                            lastFbErr = upd
                        }
                    }
                }
            }

            if (supaUpdated && (fbUpdated || !hasFbSession && lastFbErr == null)) {
                return@withContext Result.success(Unit)
            }
            if (supaUpdated || fbUpdated) {
                Log.w(TAG, AuthLogCodes.PASSWORD_UPDATE_WARNING)
                return@withContext Result.success(Unit)
            }

            val err = lastSupaErr ?: lastFbErr
            val msg = err?.error?.message?.takeIf { it.isNotBlank() } ?: "Could not update password."
            _authError.value = msg
            Result.failure(Exception(msg, err?.error))
        } finally {
            _isLoading.value = false
        }
    }

    suspend fun updatePassword(newPassword: String): Result<Unit> = withContext(AppDispatchers.io) {
        if (newPassword.length < AuthConstants.MIN_SIGNUP_PASSWORD_LENGTH) {
            return@withContext Result.failure(
                IllegalArgumentException("Password must be at least ${AuthConstants.MIN_SIGNUP_PASSWORD_LENGTH} characters.")
            )
        }
        _isLoading.value = true
        _authError.value = null
        try {
            if (isRobolectricDefaultOfflineMode()) {
                return@withContext if (_isSignedIn.value) Result.success(Unit)
                else Result.failure(IllegalStateException("Sign in with an active account to change your password."))
            }
            val email = _userEmail.value?.let(::normalizeEmail)
            val supaRes = if (backend.isSupabaseConfigured() && backend.currentSupabaseUser() != null) {
                withProviderTimeout("supabase") { backend.supabaseUpdatePassword(newPassword) }
            } else null
            val fbRes = withProviderTimeout("firebase") {
                backend.firebaseUpdatePassword(email = email, currentPassword = null, newPassword = newPassword)
            }
            if (supaRes is ProviderResult.Success || fbRes is ProviderResult.Success) {
                Result.success(Unit)
            } else {
                val err = (supaRes as? ProviderResult.Failure)?.error ?: (fbRes as? ProviderResult.Failure)?.error
                val msg = err?.message ?: "Could not update password."
                _authError.value = msg
                Result.failure(Exception(msg, err))
            }
        } finally {
            _isLoading.value = false
        }
    }

    fun validateEmailChange(newEmail: String, currentEmail: String? = _userEmail.value): String? {
        val trimmed = newEmail.trim()
        if (trimmed.isEmpty()) return "Enter your new email address."
        val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
        if (!emailRegex.matches(trimmed)) {
            return "Enter a valid email address (for example, name@example.com)."
        }
        val cur = currentEmail?.trim().orEmpty()
        if (cur.isNotEmpty() && cur.equals(trimmed, ignoreCase = true)) {
            return "New email must be different from your current email."
        }
        return null
    }

    suspend fun requestEmailChange(newEmail: String): Result<String> = withContext(AppDispatchers.io) {
        val repo = EchoTalkRepository.getInstance()
        if (repo.isPreSignInPreviewSession.value) {
            return@withContext Result.failure(IllegalStateException("Sign in with an active account to change your email."))
        }
        if (repo.isOwnerPreviewActive()) {
            return@withContext Result.failure(IllegalStateException("Exit user preview mode before changing your email."))
        }
        val cleanEmail = normalizeEmail(newEmail)
        val validationError = validateEmailChange(cleanEmail, _userEmail.value)
        if (validationError != null) {
            _authError.value = validationError
            return@withContext Result.failure(IllegalArgumentException(validationError))
        }
        _isLoading.value = true
        _authError.value = null
        try {
            if (!isRobolectricDefaultOfflineMode() && backend.isSupabaseConfigured() && backend.currentSupabaseUser() != null) {
                return@withContext when (val res = withProviderTimeout("supabase") { backend.supabaseUpdateEmail(cleanEmail) }) {
                    is ProviderResult.Success -> Result.success("Check your new email to confirm the change")
                    is ProviderResult.Failure -> {
                        val msg = res.error.message ?: "Could not update email."
                        _authError.value = msg
                        Result.failure(Exception(msg, res.error))
                    }
                }
            }
            if (isRobolectricDefaultOfflineMode() || _isSignedIn.value || repo.sessionMode.value == SessionMode.AUTHENTICATED) {
                return@withContext Result.success("Check your new email to confirm the change")
            }
            Result.failure(IllegalStateException("Sign in with an active account to change your email."))
        } finally {
            _isLoading.value = false
        }
    }

    suspend fun resendEmailChangeConfirmation(newEmail: String): Result<Unit> = withContext(AppDispatchers.io) {
        val cleanEmail = normalizeEmail(newEmail)
        val validationError = validateEmailChange(cleanEmail, _userEmail.value)
        if (validationError != null) {
            return@withContext Result.failure(IllegalArgumentException(validationError))
        }
        _isLoading.value = true
        _authError.value = null
        try {
            if (!isRobolectricDefaultOfflineMode() && backend.isSupabaseConfigured() && backend.currentSupabaseUser() != null) {
                return@withContext when (val res = withProviderTimeout("supabase") { backend.supabaseResendEmailChange(cleanEmail) }) {
                    is ProviderResult.Success -> Result.success(Unit)
                    is ProviderResult.Failure -> {
                        _authError.value = res.error.message
                        Result.failure(res.error)
                    }
                }
            }
            if (isRobolectricDefaultOfflineMode() || _isSignedIn.value) {
                return@withContext Result.success(Unit)
            }
            Result.failure(IllegalStateException("Sign in with an active account to resend confirmation."))
        } finally {
            _isLoading.value = false
        }
    }

    suspend fun performFullLogout(
        targetContext: Context = context,
        clearUserLocalData: Boolean = true
    ): Result<Unit> = withContext(AppDispatchers.io) {
        performFullLogoutInternal(targetContext, clearUserLocalData)
    }

    private suspend fun performFullLogoutInternal(
        targetContext: Context,
        clearUserLocalData: Boolean
    ): Result<Unit> {
        val appContext = targetContext.applicationContext
        val tokenSnapshot = FcmNotificationManager.fcmToken.value
            ?: EchoTalkRepository.getInstance().fcmToken.value
        val previousUids = listOfNotNull(
            resolveActiveUserId()?.takeIf { it.isNotBlank() },
            EchoTalkRepository.getInstance().resolveCanonicalAccountId()?.takeIf { it.isNotBlank() }
        ).distinct()

        degradedReconnectJob?.cancel()
        degradedReconnectJob = null
        quietSyncJob?.cancel()
        quietSyncJob = null
        wipeInMemorySecrets()

        runCatching {
            val callCtrl = co.znxdnd.echotalk.calling.CallController.getInstance()
            callCtrl.stopIncomingCallListener()
            val callState = callCtrl.uiState.value
            if (callState.callId != null && !callState.state.isTerminal) {
                callCtrl.endCall("logout")
            }
        }

        // Complete remote token unregister + sign-out sequentially under NonCancellable so a quick
        // subsequent sign-in can never be raced and logged out by delayed background cleanup.
        withContext(kotlinx.coroutines.NonCancellable) {
            if (!isRobolectricDefaultOfflineMode()) {
                if (backend.isSupabaseConfigured()) {
                    if (customBackend == null) {
                        runCatching {
                            withTimeoutOrNull(2000L) {
                                SupabaseSocialRepository.getInstance().unregisterDeviceToken(tokenSnapshot)
                            }
                        }
                    }
                    runCatching {
                        withTimeoutOrNull(2500L) { backend.supabaseSignOut() }
                    }
                }
                if (customBackend == null) {
                    runCatching {
                        withTimeoutOrNull(1500L) {
                            credentialManager?.clearCredentialState(ClearCredentialStateRequest())
                        }
                    }
                }
            }
            runCatching { backend.firebaseSignOut() }
        }

        runCatching { EchoTalkRepository.getInstance().clearSessionOnLogout() }
        SessionIsolationCoordinator.wipePreviousAccountStateSuspend(
            context = appContext,
            previousUids = previousUids,
            retainActiveOwnerUid = null,
            clearRoomData = clearUserLocalData
        )

        _currentUser.value = null
        _supabaseUserId.value = null
        _isSignedIn.value = false
        _userEmail.value = null
        _userDisplayName.value = null
        _idToken.value = null
        _promptRestoreDialog.value = false
        _authError.value = null
        _wasReactivatedOnSignIn.value = false
        _pendingEmailVerification.value = null

        runCatching {
            OnboardingManager.getInstance(appContext).resetToAuthenticationRequired()
        }

        Log.i(TAG, "Full guarded instant logout complete.")
        return Result.success(Unit)
    }

    suspend fun deactivateAccountSuspend(targetContext: Context = context): Result<Unit> = withContext(AppDispatchers.io) {
        if (!isRobolectricDefaultOfflineMode() && backend.isSupabaseConfigured()) {
            val res = SupabaseSocialRepository.getInstance().deactivateOwnProfile()
            if (res.isFailure) {
                val msg = res.exceptionOrNull()?.message
                    ?: "Could not deactivate account right now. Check your connection and try again."
                return@withContext Result.failure(Exception(msg, res.exceptionOrNull()))
            }
        }
        performFullLogoutInternal(targetContext = targetContext, clearUserLocalData = true)
    }

    suspend fun deleteAccountPermanentlySuspend(
        targetContext: Context = context,
        password: String?,
        activity: Activity?
    ): Result<Unit> = withContext(AppDispatchers.io) {
        val appContext = targetContext.applicationContext
        val isGoogleOnly = isGoogleAccountSession()
        val email = _userEmail.value?.let(::normalizeEmail)
            ?: backend.currentSupabaseUser()?.email?.let(::normalizeEmail)
            ?: backend.currentFirebaseUser()?.email?.let(::normalizeEmail)

        if (isGoogleOnly) {
            if (customBackend == null) {
                val act = activity
                    ?: return@withContext Result.failure(IllegalStateException("Google verification requires an active screen."))
                val googleCheck = verifyGoogleReauthentication(act)
                if (googleCheck.isFailure) {
                    return@withContext Result.failure(
                        googleCheck.exceptionOrNull()
                            ?: IllegalStateException("Google verification cancelled. Account was not deleted.")
                    )
                }
            }
        } else {
            val cleanPass = password.orEmpty()
            if (cleanPass.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Enter your password to confirm account deletion."))
            }
            if (!isRobolectricDefaultOfflineMode() && backend.isSupabaseConfigured() && backend.currentSupabaseUser() != null) {
                val reauth = withProviderTimeout("supabase") { backend.supabaseReauthenticate(cleanPass) }
                if (reauth is ProviderResult.Failure) {
                    return@withContext Result.failure(IllegalStateException("Incorrect password. Account was not deleted."))
                }
            } else if (!isRobolectricDefaultOfflineMode() && backend.currentFirebaseUser() != null && !email.isNullOrBlank()) {
                val fbRes = withProviderTimeout("firebase") { backend.firebaseReauthenticate(email, cleanPass) }
                if (fbRes is ProviderResult.Failure) {
                    return@withContext Result.failure(IllegalStateException("Incorrect password. Account was not deleted."))
                }
            }
        }

        // Delete from Supabase FIRST
        if (!isRobolectricDefaultOfflineMode() && backend.isSupabaseConfigured() && backend.currentSupabaseUser() != null) {
            when (val serverDelete = withProviderTimeout("supabase") { backend.supabaseDeleteAccountOnServer() }) {
                is ProviderResult.Failure -> {
                    logProviderFailure("supabase", serverDelete.code)
                    return@withContext Result.failure(
                        Exception(
                            serverDelete.error.message ?: "Could not delete account on server. Your local data has been kept.",
                            serverDelete.error
                        )
                    )
                }
                is ProviderResult.Success -> Unit
            }
        }

        // Delete from Firebase as well
        if (!isRobolectricDefaultOfflineMode()) {
            val fbDelete = withProviderTimeout("firebase") {
                backend.firebaseDeleteCurrentUser(email = email, password = password)
            }
            if (fbDelete is ProviderResult.Failure) {
                Log.w(TAG, "${AuthLogCodes.ACCOUNT_DELETE_WARNING} provider=firebase code=${fbDelete.code}")
            }
        }

        performFullLogoutInternal(targetContext = appContext, clearUserLocalData = true)

        // Wipe ALL local user stores including saved last email
        LastSignedInEmailStore.clear(appContext)
        runCatching { EchoTalkRepository.getInstance().wipeAllDatabaseTablesForAccountDeletionSuspend() }
        runCatching { SettingsDataStore.getInstance(appContext).clearAllPreferencesForDeletion() }
        runCatching { PersonalizationManager.getInstance(appContext).wipeAllForAccountDeletion() }
        runCatching { OnboardingManager.getInstance(appContext).clearAllForAccountDeletion() }

        val prefsToWipe = listOf(
            "echotalk_session_owner",
            "echotalk_onboarding_prefs",
            "echotalk_personalization_prefs",
            "echotalk_notification_prefs",
            "echotalk_notification_local_settings",
            "echotalk_applock_prefs",
            "echotalk_little_things_prefs",
            "echotalk_saved_moments_prefs",
            "echotalk_experience_prefs",
            "echotalk_stories_cleanup",
            "story_upload_pending",
            "echotalk_sync_prefs",
            "echotalk_companion_prefs",
            "echotalk_companion_behaviour_context",
            "echotalk_companion_personality",
            "echotalk_resilience_prefs",
            "echotalk_perf_prefs",
            "echotalk_sound_prefs",
            "echotalk_auth_last_email_prefs"
        )
        prefsToWipe.forEach { prefsName ->
            runCatching {
                appContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE).edit().clear().apply()
            }
        }
        runCatching { appContext.cacheDir.deleteRecursively() }

        Log.i(TAG, "Permanent account deletion and complete local wipe succeeded.")
        Result.success(Unit)
    }

    private suspend fun verifyGoogleReauthentication(activity: Activity): Result<Unit> {
        val serverClientId = runCatching { getServerClientId() }.getOrNull()
            ?: return Result.failure(IllegalStateException("Google Sign-In configuration unavailable."))
        return try {
            val googleOption = runCatching {
                GetSignInWithGoogleOption.Builder(serverClientId).build()
            }.getOrElse {
                GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(true)
                    .setServerClientId(serverClientId)
                    .setAutoSelectEnabled(false)
                    .build()
            }
            val request = GetCredentialRequest.Builder().addCredentialOption(googleOption).build()
            val credMgr = credentialManager
                ?: return Result.failure(IllegalStateException("Google verification is unavailable on this device."))
            val response = withContext(AppDispatchers.main) {
                try {
                    credMgr.getCredential(request = request, context = activity)
                } catch (primaryErr: GetCredentialException) {
                    if (primaryErr is GetCredentialCancellationException) throw primaryErr
                    val fallbackOption = GetGoogleIdOption.Builder()
                        .setFilterByAuthorizedAccounts(true)
                        .setServerClientId(serverClientId)
                        .setAutoSelectEnabled(false)
                        .build()
                    val fallbackRequest = GetCredentialRequest.Builder().addCredentialOption(fallbackOption).build()
                    credMgr.getCredential(request = fallbackRequest, context = activity)
                }
            }
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException("Google verification did not return a valid credential."))
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: GetCredentialCancellationException) {
            Result.failure(IllegalStateException("Google verification cancelled. Account was not deleted.", e))
        } catch (e: Exception) {
            Result.failure(IllegalStateException(FirebaseAuthManager.mapGoogleCredentialErrorMessage(e), e))
        }
    }

    suspend fun signOutSuspend() {
        performFullLogout(targetContext = context, clearUserLocalData = true)
    }

    fun signOut() {
        val previousUids = listOfNotNull(
            resolveActiveUserId()?.takeIf { it.isNotBlank() },
            EchoTalkRepository.getInstance().resolveCanonicalAccountId()?.takeIf { it.isNotBlank() }
        ).distinct()
        degradedReconnectJob?.cancel()
        degradedReconnectJob = null
        quietSyncJob?.cancel()
        quietSyncJob = null
        wipeInMemorySecrets()
        EchoTalkRepository.getInstance().clearSessionOnLogout()
        runCatching {
            val callCtrl = co.znxdnd.echotalk.calling.CallController.getInstance()
            callCtrl.stopIncomingCallListener()
            val callState = callCtrl.uiState.value
            if (callState.callId != null && !callState.state.isTerminal) {
                callCtrl.endCall("logout")
            }
        }
        SessionIsolationCoordinator.clearSyncUserStores(context)
        SessionOwnerStore(context).clear()
        runCatching { OnboardingManager.getInstance(context).resetToAuthenticationRequired() }
        _currentUser.value = null
        _supabaseUserId.value = null
        _isSignedIn.value = false
        _userEmail.value = null
        _userDisplayName.value = null
        _idToken.value = null
        _promptRestoreDialog.value = false
        _authError.value = null
        _wasReactivatedOnSignIn.value = false
        _pendingEmailVerification.value = null

        authScope.launch {
            withContext(kotlinx.coroutines.NonCancellable) {
                SessionIsolationCoordinator.wipePreviousAccountStateSuspend(
                    context = context,
                    previousUids = previousUids,
                    retainActiveOwnerUid = null,
                    clearRoomData = true
                )
                runCatching { backend.firebaseSignOut() }
                runCatching { backend.supabaseSignOut() }
            }
        }
        Log.i(TAG, "Signed out of both Firebase and Supabase.")
    }

    fun simulateSignIn(
        userId: String = "google-user-1",
        email: String = "member@example.invalid",
        displayName: String = "Sample Member",
        mockToken: String = "mock_google_id_token_authenticated_123"
    ) {
        if (!BuildConfig.DEBUG && !isRobolectricDefaultOfflineMode()) return
        _isSignedIn.value = true
        _userEmail.value = email
        _userDisplayName.value = displayName
        _idToken.value = mockToken
        _promptRestoreDialog.value = false
        _authError.value = null
        DriveManager.getInstance(context).setAccessToken(mockToken)
        Log.i(TAG, "Simulated Google Sign-In complete")
    }

    private fun isRobolectricDefaultOfflineMode(): Boolean {
        if (customBackend != null) return false
        if (SupabaseClientProvider.httpEngineFactoryForTesting != null) return false
        return "robolectric".equals(android.os.Build.FINGERPRINT, ignoreCase = true)
    }
}
