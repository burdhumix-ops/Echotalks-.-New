package co.znxdnd.echotalk.auth

import android.app.Activity
import android.content.Context
import android.net.Uri
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.firebase.auth.FirebaseUser
import java.security.MessageDigest
import java.security.SecureRandom
import kotlinx.coroutines.flow.StateFlow

internal data class GoogleSignInNoncePair(
    val rawNonce: String,
    val hashedNonce: String
)

/**
 * Compatibility facade forwarding all authentication operations and state to [AuthManager].
 * Preserved so existing callers and tests keep working against the single [AuthManager] engine.
 */
class FirebaseAuthManager private constructor(private val context: Context) {

    private val delegate: AuthManager = AuthManager.getInstance(context)

    companion object {
        const val TAG = "FirebaseAuthManager"

        @Volatile
        private var instance: FirebaseAuthManager? = null

        fun getInstance(context: Context): FirebaseAuthManager {
            return instance ?: synchronized(this) {
                instance ?: FirebaseAuthManager(context.applicationContext).also { instance = it }
            }
        }

        internal fun resetForTesting() {
            synchronized(this) {
                AuthManager.resetForTesting()
                instance = null
            }
        }

        internal fun mapGoogleCredentialErrorMessage(throwable: Throwable): String {
            val raw = throwable.message.orEmpty()
            return when {
                throwable is NoCredentialException ||
                    raw.contains("NoCredentialException", ignoreCase = true) ||
                    raw.contains("Cannot find a matching credential", ignoreCase = true) ||
                    raw.contains("No credentials available", ignoreCase = true) ->
                    "No Google account credential available on this device. Please sign in with username or email."
                raw.contains("DEVELOPER_ERROR", ignoreCase = true) ||
                    raw.contains("28444") ||
                    raw.contains("[10]") ||
                    raw.contains("statusCode=10", ignoreCase = true) ||
                    raw.contains("default_web_client_id", ignoreCase = true) ||
                    raw.contains("google-services.json", ignoreCase = true) ||
                    raw.contains("SHA-1", ignoreCase = true) ||
                    raw.contains("SHA1", ignoreCase = true) ||
                    raw.contains("configuration", ignoreCase = true) ->
                    "Google Sign-In is misconfigured for this build. Verify google-services.json and the signing SHA-1 fingerprint."
                raw.contains("GetCredentialUnsupportedException", ignoreCase = true) ||
                    raw.contains("GetCredentialProviderConfigurationException", ignoreCase = true) ||
                    raw.contains("no provider", ignoreCase = true) ->
                    "Google Play Services Credential Manager is unavailable or needs an update on this device."
                else ->
                    "Google Sign-In could not be completed. Please try again or use username and email."
            }
        }

        internal fun generateGoogleSignInNonce(): GoogleSignInNoncePair {
            val randomBytes = ByteArray(32)
            SecureRandom().nextBytes(randomBytes)
            val rawNonce = randomBytes.joinToString("") { "%02x".format(it) }
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(rawNonce.toByteArray(Charsets.UTF_8))
            val hashedNonce = digest.joinToString("") { "%02x".format(it) }
            return GoogleSignInNoncePair(rawNonce = rawNonce, hashedNonce = hashedNonce)
        }

        internal fun isUserInitiatedGoogleCancel(throwable: Throwable): Boolean {
            if (throwable !is GetCredentialCancellationException) return false
            val raw = throwable.message.orEmpty().trim()
            if (raw.isEmpty()) return true
            val errorIndicators = listOf(
                "developer_error",
                "28444",
                "[10]",
                "statuscode=10",
                "sha-1",
                "sha1",
                "google-services.json",
                "default_web_client_id",
                "configuration",
                "mismatch",
                "network",
                "timeout",
                "unable to",
                "failed to",
                "error",
                "cannot find",
                "no credential"
            )
            return errorIndicators.none { raw.contains(it, ignoreCase = true) }
        }
    }

    val currentUser: StateFlow<FirebaseUser?> get() = delegate.currentUser
    val supabaseUserId: StateFlow<String?> get() = delegate.supabaseUserId
    val isSignedIn: StateFlow<Boolean> get() = delegate.isSignedIn
    val userEmail: StateFlow<String?> get() = delegate.userEmail
    val userDisplayName: StateFlow<String?> get() = delegate.userDisplayName
    val idToken: StateFlow<String?> get() = delegate.idToken
    val isLoading: StateFlow<Boolean> get() = delegate.isLoading
    val authError: StateFlow<String?> get() = delegate.authError
    val wasReactivatedOnSignIn: StateFlow<Boolean> get() = delegate.wasReactivatedOnSignIn
    val pendingEmailVerification: StateFlow<PendingEmailVerificationState?> get() = delegate.pendingEmailVerification
    val promptRestoreDialog: StateFlow<Boolean> get() = delegate.promptRestoreDialog
    val isDegradedReconnecting: StateFlow<Boolean> get() = delegate.isDegradedReconnecting

    fun consumeReactivationNotice() = delegate.consumeReactivationNotice()

    fun isGoogleAccountSession(): Boolean = delegate.isGoogleAccountSession()

    fun getServerClientId(): String = delegate.getServerClientId()

    internal fun resolveServerClientId(targetContext: Context): String =
        delegate.resolveServerClientId(targetContext)

    fun resolveActiveUserId(): String? = delegate.resolveActiveUserId()

    suspend fun signInWithGoogle(
        activityContext: Context,
        onRestorePromptNeeded: ((Boolean) -> Unit)? = null
    ): Result<String> = delegate.signInWithGoogle(activityContext, onRestorePromptNeeded)

    suspend fun signInWithIdentifier(identifier: String, password: String): Result<String> =
        delegate.signInWithIdentifier(identifier, password)

    suspend fun signInWithEmail(email: String, password: String): Result<FirebaseUser?> =
        delegate.signInWithEmail(email, password)

    suspend fun signUpAccountStep1(email: String, password: String): Result<String> =
        delegate.signUpAccountStep1(email, password)

    suspend fun completeSignUpStep2(
        userId: String,
        username: String,
        avatarUri: Uri?
    ): Result<Unit> = delegate.completeSignUpStep2(userId, username, avatarUri)

    fun clearPendingEmailVerification() = delegate.clearPendingEmailVerification()

    internal fun setPendingEmailVerificationForTesting(email: String?) =
        delegate.setPendingEmailVerificationForTesting(email)

    suspend fun verifySignUpEmailCode(email: String, code: String): Result<String> =
        delegate.verifySignUpEmailCode(email, code)

    suspend fun resendSignUpEmailCode(email: String): Result<Unit> =
        delegate.resendSignUpEmailCode(email)

    suspend fun signUpWithEmail(
        email: String,
        password: String,
        displayName: String
    ): Result<FirebaseUser?> = delegate.signUpWithEmail(email, password, displayName)

    suspend fun sendPasswordReset(email: String): Result<Unit> =
        delegate.sendPasswordResetForIdentifier(email)

    suspend fun sendPasswordResetForIdentifier(identifier: String): Result<Unit> =
        delegate.sendPasswordResetForIdentifier(identifier)

    fun validateSetPassword(newPassword: String, confirmPassword: String): String? =
        delegate.validateSetPassword(newPassword, confirmPassword)

    suspend fun setPasswordForGoogleAccount(
        newPassword: String,
        confirmPassword: String
    ): Result<Unit> = delegate.setPasswordForGoogleAccount(newPassword, confirmPassword)

    fun validatePasswordChange(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String
    ): String? = delegate.validatePasswordChange(currentPassword, newPassword, confirmPassword)

    suspend fun changePasswordVerified(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String
    ): Result<Unit> = delegate.changePasswordVerified(currentPassword, newPassword, confirmPassword)

    suspend fun updatePassword(newPassword: String): Result<Unit> =
        delegate.updatePassword(newPassword)

    fun validateEmailChange(newEmail: String, currentEmail: String? = userEmail.value): String? =
        delegate.validateEmailChange(newEmail, currentEmail)

    suspend fun requestEmailChange(newEmail: String): Result<String> =
        delegate.requestEmailChange(newEmail)

    suspend fun resendEmailChangeConfirmation(newEmail: String): Result<Unit> =
        delegate.resendEmailChangeConfirmation(newEmail)

    suspend fun performFullLogout(
        targetContext: Context = context,
        clearUserLocalData: Boolean = true
    ): Result<Unit> = delegate.performFullLogout(targetContext, clearUserLocalData)

    suspend fun deactivateAccountSuspend(targetContext: Context = context): Result<Unit> =
        delegate.deactivateAccountSuspend(targetContext)

    suspend fun deleteAccountPermanentlySuspend(
        targetContext: Context = context,
        password: String?,
        activity: Activity?
    ): Result<Unit> = delegate.deleteAccountPermanentlySuspend(targetContext, password, activity)

    suspend fun signOutSuspend() = delegate.signOutSuspend()

    fun signOut() = delegate.signOut()

    fun simulateSignIn(
        userId: String = "google-user-1",
        email: String = "member@example.invalid",
        displayName: String = "Sample Member",
        mockToken: String = "mock_google_id_token_authenticated_123"
    ) = delegate.simulateSignIn(userId, email, displayName, mockToken)

    fun dismissRestorePrompt() = delegate.dismissRestorePrompt()
}
