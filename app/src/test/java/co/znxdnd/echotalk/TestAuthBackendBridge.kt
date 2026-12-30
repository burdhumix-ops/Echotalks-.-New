package co.znxdnd.echotalk

import co.znxdnd.echotalk.auth.AuthBackendBridge
import co.znxdnd.echotalk.auth.FirebaseUserRecord
import co.znxdnd.echotalk.auth.ProviderFailureKind
import co.znxdnd.echotalk.auth.ProviderResult
import co.znxdnd.echotalk.data.remote.SupabaseAuthUser
import java.io.IOException

internal class TestAuthBackendBridge : AuthBackendBridge {
    var firebaseUser: FirebaseUserRecord? = null
    var supabaseUser: SupabaseAuthUser? = null
    var supabaseConfigured: Boolean = true
    var supabaseGoogleSession: Boolean = false
    var restoreCallCount: Int = 0
    var fbSignOutCount: Int = 0
    var supaSignOutCount: Int = 0
    val fbResetEmails = mutableListOf<String>()
    val supaResetIdentifiers = mutableListOf<String>()

    var onFirebaseCreateUser: suspend (String, String) -> ProviderResult<FirebaseUserRecord> = { email, _ ->
        val rec = FirebaseUserRecord("fb-$email", email, "Echo User", emailVerified = true, providerIds = listOf("password"))
        firebaseUser = rec
        ProviderResult.Success(rec)
    }
    var onFirebaseSignIn: suspend (String, String) -> ProviderResult<FirebaseUserRecord> = { email, _ ->
        ProviderResult.Failure(ProviderFailureKind.INVALID_CREDENTIALS, "invalid_credentials", IllegalArgumentException("Bad credentials"))
    }
    var onFirebaseGoogle: suspend (String) -> ProviderResult<FirebaseUserRecord> = { _ ->
        ProviderResult.Failure(ProviderFailureKind.UNREACHABLE, "network_error", IOException("Firebase down"))
    }
    var onSupabaseSignUp: suspend (String, String, String) -> ProviderResult<SupabaseAuthUser> = { email, _, name ->
        SupabaseAuthUser(id = "supa-$email", email = email, displayName = name).let {
            supabaseUser = it
            ProviderResult.Success(it)
        }
    }
    var onSupabaseSignIn: suspend (String, String) -> ProviderResult<SupabaseAuthUser> = { _, _ ->
        ProviderResult.Failure(ProviderFailureKind.INVALID_CREDENTIALS, "invalid_credentials", IllegalArgumentException("Bad credentials"))
    }
    var onSupabaseGoogle: suspend (String, String?, String?, String?) -> ProviderResult<SupabaseAuthUser> = { _, _, _, _ ->
        ProviderResult.Failure(ProviderFailureKind.UNREACHABLE, "network_error", IOException("Supabase down"))
    }
    var onSupabaseReset: suspend (String) -> ProviderResult<Unit> = { ProviderResult.Success(Unit) }
    var onFirebaseReset: suspend (String) -> ProviderResult<Unit> = { ProviderResult.Success(Unit) }
    var onRestoreSupabase: suspend () -> SupabaseAuthUser? = { supabaseUser }
    var onSyncAccount: suspend (String, String) -> ProviderResult<Unit> = { _, _ -> ProviderResult.Success(Unit) }

    override fun currentFirebaseUser(): FirebaseUserRecord? = firebaseUser
    override fun currentSupabaseUser(): SupabaseAuthUser? = supabaseUser
    override fun isSupabaseConfigured(): Boolean = supabaseConfigured
    override fun isSupabaseGoogleSession(): Boolean = supabaseGoogleSession
    override suspend fun restoreSupabaseSession(): SupabaseAuthUser? {
        restoreCallCount += 1
        return onRestoreSupabase()
    }
    override suspend fun firebaseCreateUser(email: String, password: String) = onFirebaseCreateUser(email, password)
    override suspend fun firebaseSendEmailVerification(): ProviderResult<Unit> = ProviderResult.Success(Unit)
    override suspend fun firebaseReloadCurrentUser(): ProviderResult<FirebaseUserRecord?> = ProviderResult.Success(firebaseUser)
    override suspend fun firebaseSignInWithEmail(email: String, password: String) = onFirebaseSignIn(email, password)
    override suspend fun firebaseSignInWithGoogleIdToken(idToken: String) = onFirebaseGoogle(idToken)
    override suspend fun firebaseSendPasswordResetEmail(email: String): ProviderResult<Unit> {
        fbResetEmails.add(email)
        return onFirebaseReset(email)
    }
    override suspend fun firebaseReauthenticate(email: String, password: String) = ProviderResult.Success(Unit)
    override suspend fun firebaseUpdatePassword(email: String?, currentPassword: String?, newPassword: String) = ProviderResult.Success(Unit)
    override suspend fun firebaseUpdateDisplayName(displayName: String) = ProviderResult.Success(Unit)
    override suspend fun firebaseSignOut() {
        fbSignOutCount += 1
        firebaseUser = null
    }
    override suspend fun firebaseDeleteCurrentUser(email: String?, password: String?) = ProviderResult.Success(Unit)
    override suspend fun supabaseSignUpWithEmail(email: String, password: String, displayName: String) =
        onSupabaseSignUp(email, password, displayName)
    override suspend fun supabaseSignInWithEmail(email: String, password: String) = onSupabaseSignIn(email, password)
    override suspend fun supabaseSignInWithUsername(username: String, password: String) =
        ProviderResult.Failure(ProviderFailureKind.INVALID_CREDENTIALS, "invalid_credentials", IllegalArgumentException("Bad"))
    override suspend fun supabaseVerifyEmailCode(email: String, code: String) =
        ProviderResult.Success(SupabaseAuthUser(id = "supa-$email", email = email, displayName = "EchoTalker").also { supabaseUser = it })
    override suspend fun supabaseResendEmailCode(email: String) = ProviderResult.Success(Unit)
    override suspend fun supabaseSyncAccountFromFirebase(email: String, password: String) = onSyncAccount(email, password)
    override suspend fun supabaseSignInWithGoogleIdToken(idToken: String, fallbackEmail: String?, fallbackName: String?, rawNonce: String?) =
        onSupabaseGoogle(idToken, fallbackEmail, fallbackName, rawNonce)
    override suspend fun supabaseSendPasswordResetForIdentifier(identifier: String): ProviderResult<Unit> {
        supaResetIdentifiers.add(identifier)
        return onSupabaseReset(identifier)
    }
    override suspend fun supabaseReauthenticate(password: String) = ProviderResult.Success(Unit)
    override suspend fun supabaseUpdatePassword(newPassword: String) = ProviderResult.Success(Unit)
    override suspend fun supabaseUpdateEmail(newEmail: String) = ProviderResult.Success(Unit)
    override suspend fun supabaseResendEmailChange(newEmail: String) = ProviderResult.Success(Unit)
    override suspend fun supabaseSignOut() {
        supaSignOutCount += 1
        supabaseUser = null
    }
    override suspend fun supabaseDeleteAccountOnServer() = ProviderResult.Success(Unit)
    override suspend fun checkAndReactivateAccount(): Result<Boolean> = Result.success(false)
}
