package co.znxdnd.echotalk.data.remote

import android.content.Context
import android.util.Log
import co.znxdnd.echotalk.auth.AuthConstants
import co.znxdnd.echotalk.auth.AuthIdentifierParser
import co.znxdnd.echotalk.auth.AuthLogCodes
import co.znxdnd.echotalk.auth.EmailDeliveryErrorClassifier
import co.znxdnd.echotalk.auth.GoogleSignInRules
import co.znxdnd.echotalk.auth.ParsedIdentifier
import co.znxdnd.echotalk.auth.PasswordRuleErrorMapper
import co.znxdnd.echotalk.auth.RateLimitAuthException
import co.znxdnd.echotalk.auth.UsernameValidator
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.SignOutScope
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.providers.builtin.IDToken
import io.github.jan.supabase.auth.user.UserSession
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.postgrest
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import co.znxdnd.echotalk.utils.AppDispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

data class SupabaseAuthUser(
    val id: String,
    val email: String?,
    val displayName: String?,
    val needsEmailVerification: Boolean = false
)

data class SignedInDeviceSession(
    val sessionId: String,
    val isThisDevice: Boolean,
    val signedInAtIso: String? = null,
    val updatedAtIso: String? = null
)

class SyncAccountException(
    val code: String,
    val isReachabilityFailure: Boolean,
    message: String,
    cause: Throwable? = null
) : Exception(message, cause)

internal object EmailOtpValidator {
    fun extractDigits(raw: String): String = raw.filter { it.isDigit() }

    fun sanitizeInput(raw: String): String = extractDigits(raw).take(6)

    fun isValidSixDigitCode(raw: String): Boolean = extractDigits(raw).length == 6

    fun isNetworkMessage(rawMessage: String): Boolean {
        return rawMessage.contains("Unable to resolve host", ignoreCase = true) ||
            rawMessage.contains("timeout", ignoreCase = true) ||
            rawMessage.contains("Failed to connect", ignoreCase = true) ||
            rawMessage.contains("ConnectException", ignoreCase = true) ||
            rawMessage.contains("UnknownHostException", ignoreCase = true) ||
            rawMessage.contains("No address associated", ignoreCase = true) ||
            rawMessage.contains("network", ignoreCase = true) ||
            rawMessage.contains("offline", ignoreCase = true)
    }

    fun mapVerifyErrorMessage(rawMessage: String?, isNetwork: Boolean = false): String {
        val raw = rawMessage.orEmpty()
        return when {
            isNetwork || isNetworkMessage(raw) ->
                "No connection. Check your internet and try again."
            raw.contains("Token has expired", ignoreCase = true) ||
                raw.contains("expired", ignoreCase = true) ->
                "That code has expired. Request a new one."
            raw.contains("Invalid", ignoreCase = true) ||
                raw.contains("token", ignoreCase = true) ->
                "That code isn't right. Check it and try again."
            raw == "Enter the 6-digit code." ->
                "Enter the 6-digit code."
            else ->
                "Couldn't verify the code. Please try again."
        }
    }
}

/**
 * Coordinates Supabase Authentication (Email/Username + Password, Google ID Token, Session Restore, Password Reset).
 * Never stores service_role credentials, never logs/exposes full emails or passwords,
 * and never fabricates online success when unconfigured/offline.
 */
class SupabaseAuthService private constructor(private val context: Context) {

    companion object {
        private const val TAG = "SupabaseAuthService"

        @Volatile
        private var instance: SupabaseAuthService? = null

        fun getInstance(context: Context): SupabaseAuthService {
            return instance ?: synchronized(this) {
                instance ?: SupabaseAuthService(context.applicationContext).also { instance = it }
            }
        }

        fun resetForTesting() {
            instance = null
        }

        internal fun mapSyncAccountError(
            statusCode: Int,
            rawBody: String,
            fallbackMessage: String = "Account sync failed (HTTP $statusCode)."
        ): Pair<String, String> {
            val parsed = runCatching {
                SupabaseClientProvider.json.parseToJsonElement(rawBody).jsonObject
            }.getOrNull()
            val rawErr = parsed?.get("error")?.jsonPrimitive?.contentOrNull
            val code = parsed?.get("code")?.jsonPrimitive?.contentOrNull
                ?: when {
                    rawErr?.contains("PASSWORD_LOGIN_DISABLED", ignoreCase = true) == true -> "firebase_password_disabled"
                    rawErr.equals("invalid_credentials", ignoreCase = true) -> "sync_invalid_credentials"
                    else -> "http_$statusCode"
                }
            val errMsg = when (code) {
                "firebase_password_disabled" ->
                    "Email/Password sign-in is disabled in Firebase Console. Enable it to finish account sync."
                "server_not_configured" ->
                    "Account sync service is missing required server secrets (FIREBASE_WEB_API_KEY)."
                "http_404" ->
                    "Account sync function (sync-account) is not deployed yet."
                else -> rawErr ?: fallbackMessage
            }
            return code to errMsg
        }
    }

    private val _currentUser = MutableStateFlow<SupabaseAuthUser?>(null)
    val currentUser: StateFlow<SupabaseAuthUser?> = _currentUser.asStateFlow()

    val isConfigured: Boolean
        get() = SupabaseConfig.isConfigured

    fun isGoogleProviderSession(): Boolean {
        val client = SupabaseClientProvider.getClientOrNull() ?: return false
        return try {
            val user = client.auth.currentUserOrNull() ?: return false
            val appProvider = user.appMetadata?.get("provider")?.toString()?.trim('"')?.lowercase()
            if (appProvider == "google") return true
            val providersRaw = user.appMetadata?.get("providers")?.toString()?.lowercase().orEmpty()
            if (providersRaw.contains("google") && !providersRaw.contains("email")) return true
            false
        } catch (_: Exception) {
            false
        }
    }

    suspend fun restoreSession(): SupabaseAuthUser? = withContext(AppDispatchers.io) {
        val client = SupabaseClientProvider.getClientOrNull() ?: return@withContext null
        try {
            client.auth.awaitInitialization()
            val session = client.auth.currentSessionOrNull() ?: return@withContext null
            val verifiedUser = try {
                client.auth.retrieveUserForCurrentSession(updateSession = true)
            } catch (err: Exception) {
                if (isNetworkError(err)) {
                    session.user ?: client.auth.currentUserOrNull()
                } else if (isInvalidOrExpiredSessionError(err)) {
                    Log.w(TAG, "Stored session invalid or expired; clearing local session.")
                    runCatching { client.auth.signOut(SignOutScope.LOCAL) }
                    _currentUser.value = null
                    return@withContext null
                } else {
                    if (err is kotlinx.coroutines.CancellationException) throw err
                    session.user ?: client.auth.currentUserOrNull()
                }
            }
            val userInfo = verifiedUser ?: session.user ?: client.auth.currentUserOrNull()
            val mapped = userInfo?.let {
                SupabaseAuthUser(
                    id = it.id,
                    email = it.email,
                    displayName = it.userMetadata?.get("full_name")?.toString()?.trim('"')
                )
            }
            _currentUser.value = mapped
            mapped
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (_: Exception) {
            Log.w(TAG, AuthLogCodes.SESSION_RESTORE_WARNING)
            null
        }
    }

    private fun isInvalidOrExpiredSessionError(e: Throwable): Boolean {
        if (e is RestException && (e.statusCode == 401 || e.statusCode == 403 || e.statusCode == 404)) {
            return true
        }
        val raw = e.message.orEmpty()
        return raw.contains("session_not_found", ignoreCase = true) ||
            raw.contains("JWT expired", ignoreCase = true) ||
            raw.contains("bad_jwt", ignoreCase = true) ||
            raw.contains("invalid claim", ignoreCase = true) ||
            raw.contains("User from sub claim in JWT does not exist", ignoreCase = true) ||
            raw.contains("invalid refresh token", ignoreCase = true) ||
            raw.contains("Refresh Token Not Found", ignoreCase = true)
    }

    fun getCurrentUserIdOrNull(): String? {
        if (!SupabaseClientProvider.isInitialized) {
            return _currentUser.value?.id
        }
        val client = SupabaseClientProvider.getClientOrNull() ?: return _currentUser.value?.id
        return try {
            client.auth.currentUserOrNull()?.id ?: _currentUser.value?.id
        } catch (_: Exception) {
            _currentUser.value?.id
        }
    }

    suspend fun refreshSessionIfNeeded(): Boolean = withContext(AppDispatchers.io) {
        val client = SupabaseClientProvider.getClientOrNull() ?: return@withContext false
        return@withContext try {
            client.auth.awaitInitialization()
            if (client.auth.currentSessionOrNull() == null) {
                false
            } else {
                client.auth.refreshCurrentSession()
                val user = client.auth.currentUserOrNull()
                if (user != null) {
                    _currentUser.value = SupabaseAuthUser(
                        id = user.id,
                        email = user.email,
                        displayName = user.userMetadata?.get("full_name")?.toString()?.trim('"')
                    )
                    true
                } else {
                    false
                }
            }
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (_: Exception) {
            Log.w(TAG, AuthLogCodes.SESSION_REFRESH_SKIPPED)
            false
        }
    }

    suspend fun signInWithEmail(email: String, password: String): Result<SupabaseAuthUser> = withContext(AppDispatchers.io) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured. Add SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY in Secrets."))
        try {
            client.auth.signInWith(Email) {
                this.email = email.trim()
                this.password = password
            }
            mapActiveSessionToUser(
                client = client,
                missingSessionMessage = "Authentication completed without an active user session."
            )
        } catch (e: Exception) {
            Result.failure(mapAuthThrowable(e))
        }
    }

    private suspend fun mapActiveSessionToUser(
        client: SupabaseClient,
        missingSessionMessage: String
    ): Result<SupabaseAuthUser> {
        val user = client.auth.currentUserOrNull()
            ?: return Result.failure(IllegalStateException(missingSessionMessage))
        val mapped = SupabaseAuthUser(
            id = user.id,
            email = user.email,
            displayName = user.userMetadata?.get("full_name")?.toString()?.trim('"')
        )
        _currentUser.value = mapped
        return Result.success(mapped)
    }

    @OptIn(kotlin.time.ExperimentalTime::class)
    suspend fun signInWithUsername(username: String, password: String): Result<SupabaseAuthUser> = withContext(AppDispatchers.io) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured. Add SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY in Secrets."))
        val cleanUsername = UsernameValidator.normalize(username)
        if (cleanUsername.isBlank() || password.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException(AuthConstants.GENERIC_INVALID_CREDENTIALS))
        }
        try {
            val response = client.functions.invoke(
                function = SupabaseConfig.EDGE_FN_LOGIN_WITH_USERNAME,
                body = buildJsonObject {
                    put("username", cleanUsername)
                    put("password", password)
                }
            )
            val bodyText = response.bodyAsText()
            if (!response.status.isSuccess()) {
                return@withContext Result.failure(parseEdgeFunctionFailure(response.status.value, bodyText))
            }

            val root = SupabaseClientProvider.json.parseToJsonElement(bodyText).jsonObject
            val sessionObj = root["session"]?.jsonObject
                ?: return@withContext Result.failure(Exception(AuthConstants.GENERIC_INVALID_CREDENTIALS))
            val accessToken = sessionObj["access_token"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val refreshToken = sessionObj["refresh_token"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val expiresIn = sessionObj["expires_in"]?.jsonPrimitive?.longOrNull ?: 3600L
            val tokenType = sessionObj["token_type"]?.jsonPrimitive?.contentOrNull ?: "bearer"

            if (accessToken.isBlank() || refreshToken.isBlank()) {
                return@withContext Result.failure(Exception(AuthConstants.GENERIC_INVALID_CREDENTIALS))
            }

            client.auth.importSession(
                UserSession(
                    accessToken = accessToken,
                    refreshToken = refreshToken,
                    expiresIn = expiresIn,
                    tokenType = tokenType,
                    user = null
                )
            )
            runCatching { client.auth.retrieveUserForCurrentSession(updateSession = true) }

            val userObj = root["user"]?.jsonObject
            val importedUser = client.auth.currentUserOrNull()
            val resolvedId = importedUser?.id
                ?: userObj?.get("id")?.jsonPrimitive?.contentOrNull
                ?: return@withContext Result.failure(IllegalStateException("Username sign-in succeeded without a user ID."))
            val resolvedDisplayName = importedUser?.userMetadata?.get("full_name")?.toString()?.trim('"')
                ?: userObj?.get("display_name")?.jsonPrimitive?.contentOrNull
                ?: cleanUsername

            val mapped = SupabaseAuthUser(
                id = resolvedId,
                email = importedUser?.email, // Never returned by Edge Function; populated only if session includes it
                displayName = resolvedDisplayName
            )
            _currentUser.value = mapped
            Result.success(mapped)
        } catch (e: RestException) {
            Result.failure(parseRestExceptionFailure(e))
        } catch (e: Exception) {
            Result.failure(mapAuthThrowable(e))
        }
    }

    suspend fun signUpWithEmail(
        email: String,
        password: String,
        displayName: String
    ): Result<SupabaseAuthUser> = withContext(AppDispatchers.io) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured. Add SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY in Secrets."))
        try {
            val cleanName = displayName.trim().ifBlank { "Member" }
            client.auth.signUpWith(Email) {
                this.email = email.trim()
                this.password = password
                data = buildJsonObject {
                    put("full_name", cleanName)
                    put("name", cleanName)
                }
            }
            val user = client.auth.currentUserOrNull()
                ?: return@withContext Result.success(
                    SupabaseAuthUser(
                        id = "",
                        email = email.trim(),
                        displayName = cleanName,
                        needsEmailVerification = true
                    )
                )
            val mapped = SupabaseAuthUser(
                id = user.id,
                email = user.email,
                displayName = cleanName,
                needsEmailVerification = false
            )
            _currentUser.value = mapped
            Result.success(mapped)
        } catch (e: Exception) {
            Result.failure(mapAuthThrowable(e))
        }
    }

    suspend fun verifyEmailCode(email: String, code: String): Result<SupabaseAuthUser> = withContext(AppDispatchers.io) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured. Add SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY in Secrets."))
        try {
            val cleanEmail = email.trim()
            val cleanCode = EmailOtpValidator.extractDigits(code)
            require(cleanCode.length == 6) { "Enter the 6-digit code." }
            client.auth.verifyEmailOtp(
                type = OtpType.Email.SIGNUP,
                email = cleanEmail,
                token = cleanCode
            )
            mapActiveSessionToUser(
                client = client,
                missingSessionMessage = "Couldn't verify the code. Please try again."
            )
        } catch (e: Exception) {
            Result.failure(mapEmailOtpThrowable(e))
        }
    }

    suspend fun resendEmailCode(email: String): Result<Unit> = withContext(AppDispatchers.io) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured. Add SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY in Secrets."))
        try {
            client.auth.resendEmail(
                type = OtpType.Email.SIGNUP,
                email = email.trim()
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(
                if (isNetworkError(e)) {
                    Exception("No connection. Check your internet and try again.", e)
                } else {
                    mapAuthThrowable(e)
                }
            )
        }
    }

    suspend fun syncAccountFromFirebase(email: String, password: String): Result<Unit> = withContext(AppDispatchers.io) {
        val cleanEmail = email.trim().lowercase()
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(
                SyncAccountException(
                    code = "supabase_not_configured",
                    isReachabilityFailure = false,
                    message = SupabaseConfig.missingConfigErrorMessage()
                )
            )
        try {
            val response = client.functions.invoke(
                function = SupabaseConfig.EDGE_FN_SYNC_ACCOUNT,
                body = buildJsonObject {
                    put("email", cleanEmail)
                    put("password", password)
                }
            )
            val bodyText = response.bodyAsText()
            if (response.status.isSuccess()) {
                return@withContext Result.success(Unit)
            }
            val (code, errMsg) = mapSyncAccountError(response.status.value, bodyText)
            val reachability = response.status.value >= 500 ||
                code == "firebase_unavailable" ||
                code == "firebase_timeout"
            Log.w(TAG, "${AuthLogCodes.SYNC_ACCOUNT_FAILED}:$code")
            Result.failure(
                SyncAccountException(
                    code = code,
                    isReachabilityFailure = reachability,
                    message = errMsg
                )
            )
        } catch (e: RestException) {
            val raw = e.description ?: e.message.orEmpty()
            val (code, errMsg) = mapSyncAccountError(
                statusCode = e.statusCode,
                rawBody = raw,
                fallbackMessage = AuthConstants.OFFLINE_ERROR_MESSAGE
            )
            val reachability = e.statusCode >= 500 || isNetworkError(e)
            Log.w(TAG, "${AuthLogCodes.SYNC_ACCOUNT_FAILED}:$code")
            Result.failure(
                SyncAccountException(
                    code = code,
                    isReachabilityFailure = reachability,
                    message = errMsg,
                    cause = e
                )
            )
        } catch (e: Exception) {
            val reachability = isNetworkError(e)
            Log.w(TAG, AuthLogCodes.SYNC_ACCOUNT_FAILED)
            Result.failure(
                SyncAccountException(
                    code = if (reachability) "network_error" else "sync_exception",
                    isReachabilityFailure = reachability,
                    message = if (reachability) AuthConstants.OFFLINE_ERROR_MESSAGE else "Could not sync your account. Please try again.",
                    cause = e
                )
            )
        }
    }

    suspend fun signInWithGoogleIdToken(
        idToken: String,
        fallbackEmail: String? = null,
        fallbackName: String? = null,
        rawNonce: String? = null
    ): Result<SupabaseAuthUser> = withContext(AppDispatchers.io) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured. Add SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY in Secrets."))
        try {
            runCatching { client.auth.awaitInitialization() }
            client.auth.signInWith(IDToken) {
                this.idToken = idToken
                this.provider = Google
                if (!rawNonce.isNullOrBlank()) {
                    this.nonce = rawNonce
                }
            }
            val user = client.auth.currentUserOrNull()
                ?: client.auth.currentSessionOrNull()?.user
                ?: runCatching { client.auth.retrieveUserForCurrentSession(updateSession = true) }.getOrNull()
                ?: return@withContext Result.failure(IllegalStateException("Google sign-in did not establish a Supabase session."))
            val mapped = SupabaseAuthUser(
                id = user.id,
                email = user.email ?: fallbackEmail,
                displayName = user.userMetadata?.get("full_name")?.toString()?.trim('"') ?: fallbackName
            )
            _currentUser.value = mapped
            Result.success(mapped)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            val mapped = if (GoogleSignInRules.isEmailAlreadyLinkedToPasswordError(e.message.orEmpty())) {
                Exception(GoogleSignInRules.GOOGLE_LINK_FAILED_MESSAGE, e)
            } else {
                mapAuthThrowable(e)
            }
            Log.w(TAG, AuthLogCodes.GOOGLE_EXCHANGE_FAILED)
            Result.failure(mapped)
        }
    }

    suspend fun sendPasswordResetEmail(email: String): Result<Unit> =
        sendPasswordResetForIdentifier(email)

    suspend fun sendPasswordResetForIdentifier(identifier: String): Result<Unit> = withContext(AppDispatchers.io) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(
                IllegalStateException("Password reset requires a configured Supabase project with email delivery enabled.")
            )
        val parsed = AuthIdentifierParser.parse(identifier)
        if (parsed is ParsedIdentifier.Empty) {
            return@withContext Result.failure(IllegalArgumentException("Enter your username or email."))
        }
        try {
            when (parsed) {
                is ParsedIdentifier.Username -> {
                    val response = client.functions.invoke(
                        function = SupabaseConfig.EDGE_FN_REQUEST_PASSWORD_RESET,
                        body = buildJsonObject {
                            put("identifier", parsed.normalized)
                        }
                    )
                    if (response.status.isSuccess()) {
                        Result.success(Unit)
                    } else {
                        val errBody = runCatching { response.bodyAsText() }.getOrNull()
                        if (EmailDeliveryErrorClassifier.isEmailDeliveryFailure(errBody, response.status.value)) {
                            Result.failure(IllegalStateException(AuthConstants.EMAIL_DELIVERY_ERROR_MESSAGE))
                        } else {
                            // Never enumerate accounts
                            Result.success(Unit)
                        }
                    }
                }
                is ParsedIdentifier.Email -> {
                    val primaryRes = runCatching {
                        client.auth.resetPasswordForEmail(parsed.normalized)
                    }
                    if (primaryRes.isSuccess) {
                        Result.success(Unit)
                    } else {
                        val primaryErr = primaryRes.exceptionOrNull()
                        if (isNetworkError(primaryErr)) {
                            return@withContext Result.failure(Exception(AuthConstants.OFFLINE_ERROR_MESSAGE, primaryErr))
                        }
                        if (EmailDeliveryErrorClassifier.isEmailDeliveryFailure(primaryErr?.message)) {
                            return@withContext Result.failure(IllegalStateException(AuthConstants.EMAIL_DELIVERY_ERROR_MESSAGE, primaryErr))
                        }
                        val fnResp = client.functions.invoke(
                            function = SupabaseConfig.EDGE_FN_REQUEST_PASSWORD_RESET,
                            body = buildJsonObject { put("identifier", parsed.normalized) }
                        )
                        val fnBody = runCatching { fnResp.bodyAsText() }.getOrNull()
                        if (!fnResp.status.isSuccess() && EmailDeliveryErrorClassifier.isEmailDeliveryFailure(fnBody, fnResp.status.value)) {
                            Result.failure(IllegalStateException(AuthConstants.EMAIL_DELIVERY_ERROR_MESSAGE))
                        } else {
                            Result.success(Unit)
                        }
                    }
                }
                ParsedIdentifier.Empty -> Result.failure(IllegalArgumentException("Enter your username or email."))
            }
        } catch (e: Exception) {
            when {
                isNetworkError(e) ->
                    Result.failure(Exception(AuthConstants.OFFLINE_ERROR_MESSAGE, e))
                EmailDeliveryErrorClassifier.isEmailDeliveryFailure(e.message, (e as? RestException)?.statusCode) ->
                    Result.failure(IllegalStateException(AuthConstants.EMAIL_DELIVERY_ERROR_MESSAGE, e))
                else ->
                    // Non-enumerating safety: unknown emails/usernames return success
                    Result.success(Unit)
            }
        }
    }

    suspend fun updatePassword(newPassword: String): Result<Unit> = withContext(AppDispatchers.io) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(
                IllegalStateException("Backend is not configured. Password change requires an active Supabase session.")
            )
        try {
            client.auth.updateUser {
                password = newPassword
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(mapAuthThrowable(e))
        }
    }

    suspend fun updateEmail(newEmail: String): Result<Unit> = withContext(AppDispatchers.io) {
        val clean = newEmail.trim()
        val parsed = AuthIdentifierParser.parse(clean)
        if (parsed !is ParsedIdentifier.Email) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid email address."))
        }
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(
                IllegalStateException("Backend is not configured. Email change requires an active Supabase session.")
            )
        try {
            client.auth.updateUser {
                email = parsed.normalized
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(mapAuthThrowable(e))
        }
    }

    suspend fun resendEmailChange(newEmail: String): Result<Unit> = withContext(AppDispatchers.io) {
        val clean = newEmail.trim()
        val parsed = AuthIdentifierParser.parse(clean)
        if (parsed !is ParsedIdentifier.Email) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid email address."))
        }
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(
                IllegalStateException("Backend is not configured. Resending email confirmation requires an active session.")
            )
        try {
            client.auth.resendEmail(OtpType.Email.EMAIL_CHANGE, parsed.normalized)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(mapAuthThrowable(e))
        }
    }

    /**
     * Re-authenticates the active Supabase user by verifying their password before sensitive actions
     * like changing the password or permanent account deletion. Never logs or retains the password.
     */
    suspend fun reauthenticateWithPassword(password: String): Result<Unit> = withContext(AppDispatchers.io) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        if (isGoogleProviderSession()) {
            return@withContext Result.failure(
                IllegalStateException("Password verification is unavailable for Google sign-in accounts.")
            )
        }
        var user = client.auth.currentUserOrNull()
            ?: runCatching { client.auth.retrieveUserForCurrentSession(updateSession = true) }.getOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Sign in again to verify your password."))
        var email = user.email
        if (email.isNullOrBlank()) {
            user = runCatching { client.auth.retrieveUserForCurrentSession(updateSession = true) }.getOrNull()
                ?: user
            email = user.email
        }
        if (email.isNullOrBlank()) {
            return@withContext Result.failure(IllegalStateException("Password verification unavailable for this account."))
        }
        try {
            client.auth.signInWith(Email) {
                this.email = email
                this.password = password
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(mapAuthThrowable(e))
        }
    }

    suspend fun signOut() = withContext(AppDispatchers.io + kotlinx.coroutines.NonCancellable) {
        try {
            SupabaseClientProvider.getClientOrNull()?.auth?.signOut(SignOutScope.LOCAL)
        } catch (_: Exception) {
            Log.w(TAG, AuthLogCodes.SIGNOUT_WARNING)
        } finally {
            _currentUser.value = null
        }
    }

    /**
     * Lists active signed-in sessions for this account without storing or returning device names, IP addresses, or locations.
     */
    suspend fun fetchSignedInDevices(): Result<List<SignedInDeviceSession>> = withContext(AppDispatchers.io) {
        val client = SupabaseClientProvider.getClientOrNull()
        val currentSessionId = extractCurrentJwtSessionId(client)
        val fallbackCurrent = SignedInDeviceSession(
            sessionId = currentSessionId ?: "current",
            isThisDevice = true
        )
        if (client == null) {
            return@withContext Result.success(listOf(fallbackCurrent))
        }
        val rpcResult = runCatching {
            val response = client.postgrest.rpc("my_active_sessions")
            val body = response.data
            val jsonArr = SupabaseClientProvider.json.parseToJsonElement(body).jsonArray
            parseSignedInSessionsJson(jsonArr, currentSessionId)
        }.getOrNull()
        val finalSessions = if (!rpcResult.isNullOrEmpty()) rpcResult else listOf(fallbackCurrent)
        Result.success(finalSessions)
    }

    suspend fun endMySession(sessionId: String): Result<Unit> = withContext(AppDispatchers.io) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(Exception(AuthConstants.OFFLINE_ERROR_MESSAGE))
        return@withContext try {
            client.postgrest.rpc(
                function = "end_my_session",
                parameters = buildJsonObject {
                    put("p_session", sessionId)
                }
            )
            Result.success(Unit)
        } catch (e: Exception) {
            if (isNetworkError(e)) {
                Result.failure(Exception(AuthConstants.OFFLINE_ERROR_MESSAGE, e))
            } else {
                Result.failure(mapAuthThrowable(e))
            }
        }
    }

    suspend fun signOutOtherDevices(): Result<Unit> = withContext(AppDispatchers.io) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.success(Unit)
        return@withContext try {
            client.auth.signOut(SignOutScope.OTHERS)
            Result.success(Unit)
        } catch (e: Exception) {
            if (isNetworkError(e)) {
                Result.failure(Exception(AuthConstants.OFFLINE_ERROR_MESSAGE, e))
            } else {
                Result.failure(mapAuthThrowable(e))
            }
        }
    }

    private fun extractCurrentJwtSessionId(client: SupabaseClient?): String? {
        return try {
            val token = client?.auth?.currentSessionOrNull()?.accessToken ?: return null
            val parts = token.split(".")
            if (parts.size < 2) return null
            val decoded = android.util.Base64.decode(parts[1], android.util.Base64.URL_SAFE or android.util.Base64.NO_PADDING)
            val payload = SupabaseClientProvider.json.parseToJsonElement(String(decoded, Charsets.UTF_8)).jsonObject
            payload["session_id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    internal fun parseSignedInSessionsJson(
        array: JsonArray,
        currentSessionId: String?
    ): List<SignedInDeviceSession> {
        val mapped = array.mapIndexedNotNull { index, el ->
            val obj = el as? JsonObject ?: return@mapIndexedNotNull null
            val sid = obj["id"]?.jsonPrimitive?.contentOrNull
                ?: obj["session_id"]?.jsonPrimitive?.contentOrNull
                ?: "session-$index"
            val createdAt = obj["created_at"]?.jsonPrimitive?.contentOrNull
            val updatedAt = obj["updated_at"]?.jsonPrimitive?.contentOrNull
            val isCurrent = if (!currentSessionId.isNullOrBlank()) {
                sid == currentSessionId
            } else {
                index == 0
            }
            SignedInDeviceSession(
                sessionId = sid,
                isThisDevice = isCurrent,
                signedInAtIso = createdAt,
                updatedAtIso = updatedAt
            )
        }
        return mapped.sortedByDescending { it.isThisDevice }
    }

    internal fun parseEdgeFunctionFailure(statusCode: Int, bodyText: String): Exception {
        val parsed = runCatching {
            SupabaseClientProvider.json.parseToJsonElement(bodyText).jsonObject
        }.getOrNull()
        val code = parsed?.get("code")?.jsonPrimitive?.contentOrNull.orEmpty()
        val errMsg = parsed?.get("error")?.jsonPrimitive?.contentOrNull.orEmpty()
        if (statusCode == 403 || code == "account_unavailable" || errMsg.contains("account_unavailable", ignoreCase = true) || errMsg.contains("This account is unavailable", ignoreCase = true)) {
            return SecurityException(AuthConstants.ACCOUNT_UNAVAILABLE_MESSAGE)
        }
        val retryAfter = parsed?.get("retry_after")?.jsonPrimitive?.longOrNull
        if (statusCode == 429 || (retryAfter != null && retryAfter > 0L)) {
            val sec = (retryAfter ?: 60L).coerceAtLeast(1L)
            return RateLimitAuthException(sec, "Too many sign-in attempts. Try again in ${sec}s.")
        }
        if (EmailDeliveryErrorClassifier.isEmailDeliveryFailure(errMsg.ifBlank { bodyText }, statusCode)) {
            return IllegalStateException(AuthConstants.EMAIL_DELIVERY_ERROR_MESSAGE)
        }
        return Exception(AuthConstants.GENERIC_INVALID_CREDENTIALS)
    }

    private fun parseRestExceptionFailure(e: RestException): Exception {
        val raw = e.description ?: e.message.orEmpty()
        val statusCode = e.statusCode
        if (statusCode == 403 || raw.contains("account_unavailable", ignoreCase = true) || raw.contains("This account is unavailable", ignoreCase = true)) {
            return SecurityException(AuthConstants.ACCOUNT_UNAVAILABLE_MESSAGE, e)
        }
        if (EmailDeliveryErrorClassifier.isEmailDeliveryFailure(raw, statusCode)) {
            return IllegalStateException(AuthConstants.EMAIL_DELIVERY_ERROR_MESSAGE, e)
        }
        if (statusCode == 429 || raw.contains("retry_after", ignoreCase = true) || raw.contains("Too many", ignoreCase = true)) {
            val retryMatch = Regex("\"retry_after\"\\s*:\\s*(\\d+)").find(raw)
            val sec = retryMatch?.groupValues?.getOrNull(1)?.toLongOrNull()?.coerceAtLeast(1L) ?: 60L
            return RateLimitAuthException(sec, "Too many sign-in attempts. Try again in ${sec}s.")
        }
        if (statusCode == 401 || statusCode == 400) {
            return Exception(AuthConstants.GENERIC_INVALID_CREDENTIALS, e)
        }
        return mapAuthThrowable(e)
    }

    internal fun isReachabilityThrowable(e: Throwable?): Boolean {
        if (e is SyncAccountException) return e.isReachabilityFailure
        if (e is RestException && e.statusCode >= 500) return true
        return isNetworkError(e)
    }

    private fun isNetworkError(e: Throwable?): Boolean {
        var cur: Throwable? = e
        while (cur != null) {
            if (cur is kotlinx.coroutines.TimeoutCancellationException ||
                cur is java.net.UnknownHostException ||
                cur is java.net.ConnectException ||
                cur is java.net.SocketTimeoutException ||
                cur is java.io.IOException
            ) {
                return true
            }
            val raw = cur.message.orEmpty()
            if (EmailOtpValidator.isNetworkMessage(raw)) {
                return true
            }
            cur = cur.cause
        }
        return false
    }

    internal fun mapEmailOtpThrowable(e: Throwable): Exception {
        if (e is SecurityException) return e
        val msg = EmailOtpValidator.mapVerifyErrorMessage(
            rawMessage = e.message,
            isNetwork = isNetworkError(e)
        )
        return Exception(msg, e)
    }

    internal fun mapAuthThrowable(e: Throwable): Exception {
        if (e is RateLimitAuthException) return e
        val raw = e.message.orEmpty()
        val statusCode = (e as? RestException)?.statusCode
        val mapped = when {
            EmailDeliveryErrorClassifier.isEmailDeliveryFailure(raw, statusCode) ->
                AuthConstants.EMAIL_DELIVERY_ERROR_MESSAGE
            raw.contains("Unacceptable audience", ignoreCase = true) ||
                (raw.contains("audience", ignoreCase = true) && raw.contains("id_token", ignoreCase = true)) ->
                "Google Sign-In client ID is not authorized in Supabase Google Auth settings."
            raw.contains("Unsupported provider", ignoreCase = true) ||
                raw.contains("provider is not enabled", ignoreCase = true) ->
                "Google Sign-In is not enabled in Supabase Authentication providers."
            raw.contains("nonces mismatch", ignoreCase = true) ||
                raw.contains("invalid nonce", ignoreCase = true) ||
                raw.contains("passed nonce", ignoreCase = true) ||
                raw.contains("nonce", ignoreCase = true) ->
                "Google Sign-In verification mismatch. Please try again."
            raw.contains("Bad ID token", ignoreCase = true) ||
                raw.contains("invalid id_token", ignoreCase = true) ->
                "Google credential could not be verified. Please try again."
            raw.contains("Invalid login credentials", ignoreCase = true) ||
                raw.contains("invalid_credentials", ignoreCase = true) ||
                raw.contains("user not found", ignoreCase = true) ||
                raw.contains("wrong password", ignoreCase = true) ->
                AuthConstants.GENERIC_INVALID_CREDENTIALS
            raw.contains("Email not confirmed", ignoreCase = true) ->
                "Please confirm your email address before signing in."
            GoogleSignInRules.isEmailAlreadyLinkedToPasswordError(raw) && raw.contains("google", ignoreCase = true) ->
                GoogleSignInRules.GOOGLE_LINK_FAILED_MESSAGE
            raw.contains("User already registered", ignoreCase = true) ->
                "An account with this email already exists."
            raw.contains("same_password", ignoreCase = true) ||
                raw.contains("different from the old password", ignoreCase = true) ->
                "New password must be different from your current password."
            raw.contains("weak_password", ignoreCase = true) ||
                raw.contains("weak-password", ignoreCase = true) ||
                raw.contains("should be at least", ignoreCase = true) ||
                raw.contains("Password should contain", ignoreCase = true) ->
                PasswordRuleErrorMapper.mapServerWeakPasswordError(raw)
            raw.contains("Auth session missing", ignoreCase = true) ||
                raw.contains("session_not_found", ignoreCase = true) ||
                raw.contains("JWT expired", ignoreCase = true) ->
                "Your session expired. Sign in again to continue."
            raw.contains("rate limit", ignoreCase = true) || raw.contains("over_email_send_rate_limit", ignoreCase = true) -> {
                return RateLimitAuthException(60L, "Too many attempts right now. Please wait 60s and try again.")
            }
            isNetworkError(e) -> AuthConstants.OFFLINE_ERROR_MESSAGE
            raw.isNotBlank() -> {
                val firstLine = raw.substringBefore("\nURL:").substringBefore("\nHeaders:").trim()
                if (firstLine.isNotBlank() && firstLine.length <= 180) firstLine
                else "Authentication failed. Please try again."
            }
            else -> "Authentication failed. Please try again."
        }
        return Exception(mapped, e)
    }
}
