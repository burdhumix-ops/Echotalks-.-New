package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.auth.AuthBackendBridge
import co.znxdnd.echotalk.auth.AuthConstants
import co.znxdnd.echotalk.auth.AuthInFlightException
import co.znxdnd.echotalk.auth.AuthManager
import co.znxdnd.echotalk.auth.CheckEmailRequiredException
import co.znxdnd.echotalk.auth.FirebaseUserRecord
import co.znxdnd.echotalk.auth.LastSignedInEmailStore
import co.znxdnd.echotalk.auth.OnboardingManager
import co.znxdnd.echotalk.auth.OnboardingState
import co.znxdnd.echotalk.auth.ProviderFailureKind
import co.znxdnd.echotalk.auth.ProviderResult
import co.znxdnd.echotalk.auth.ProvidersUnreachableException
import co.znxdnd.echotalk.auth.SessionOwnerStore
import co.znxdnd.echotalk.data.remote.SupabaseAuthUser
import co.znxdnd.echotalk.ui.screens.AuthViewModel
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthManagerReliableSignInTest {

    private val testDispatcher = RobolectricTestCleanup.createTestDispatcher()
    private lateinit var context: Context
    private lateinit var fakeBackend: FakeAuthBackendBridge

    private class FakeAuthBackendBridge : AuthBackendBridge {
        var firebaseUser: FirebaseUserRecord? = null
        var supabaseUser: SupabaseAuthUser? = null
        var supabaseConfigured: Boolean = true
        var supabaseGoogleSession: Boolean = false

        val fbCreateEmails = mutableListOf<String>()
        val fbSignInEmails = mutableListOf<String>()
        val supaSignInEmails = mutableListOf<String>()
        val syncAccountCalls = mutableListOf<Pair<String, String>>()
        val fbResetEmails = mutableListOf<String>()
        val supaResetIdentifiers = mutableListOf<String>()
        var fbVerificationEmailCount = 0
        var fbSignOutCount = 0
        var supaSignOutCount = 0
        var fbPasswordUpdates = mutableListOf<String>()
        var supaPasswordUpdates = mutableListOf<String>()
        var fbDeleteCount = 0
        var supaDeleteCount = 0
        var googleFbTokenCalls = mutableListOf<String>()
        var googleSupaTokenCalls = mutableListOf<String>()

        var onFirebaseCreateUser: suspend (String, String) -> ProviderResult<FirebaseUserRecord> = { email, _ ->
            val rec = FirebaseUserRecord("fb-$email", email, "User", emailVerified = false, providerIds = listOf("password"))
            firebaseUser = rec
            ProviderResult.Success(rec)
        }
        var onFirebaseSendVerification: suspend () -> ProviderResult<Unit> = { ProviderResult.Success(Unit) }
        var onFirebaseReload: suspend () -> ProviderResult<FirebaseUserRecord?> = { ProviderResult.Success(firebaseUser) }
        var onFirebaseSignIn: suspend (String, String) -> ProviderResult<FirebaseUserRecord> = { email, _ ->
            ProviderResult.Failure(ProviderFailureKind.INVALID_CREDENTIALS, "invalid_credentials", IllegalArgumentException("Bad creds"))
        }
        var onFirebaseGoogle: suspend (String) -> ProviderResult<FirebaseUserRecord> = { _ ->
            ProviderResult.Failure(ProviderFailureKind.UNREACHABLE, "network_error", IOException("Firebase down"))
        }
        var onFirebaseReset: suspend (String) -> ProviderResult<Unit> = { ProviderResult.Success(Unit) }
        var onFirebaseReauth: suspend (String, String) -> ProviderResult<Unit> = { _, _ -> ProviderResult.Success(Unit) }
        var onFirebaseUpdatePassword: suspend (String?, String?, String) -> ProviderResult<Unit> = { _, _, _ -> ProviderResult.Success(Unit) }
        var onFirebaseDelete: suspend (String?, String?) -> ProviderResult<Unit> = { _, _ ->
            firebaseUser = null
            ProviderResult.Success(Unit)
        }

        var onSupabaseSignUp: suspend (String, String, String) -> ProviderResult<SupabaseAuthUser> = { email, _, _ ->
            ProviderResult.Success(SupabaseAuthUser(id = "supa-$email", email = email, displayName = "EchoTalker", needsEmailVerification = true))
        }
        var onSupabaseSignIn: suspend (String, String) -> ProviderResult<SupabaseAuthUser> = { _, _ ->
            ProviderResult.Failure(ProviderFailureKind.INVALID_CREDENTIALS, "invalid_credentials", IllegalArgumentException("Bad creds"))
        }
        var onSupabaseSyncAccount: suspend (String, String) -> ProviderResult<Unit> = { _, _ ->
            ProviderResult.Success(Unit)
        }
        var onSupabaseGoogle: suspend (String, String?, String?, String?) -> ProviderResult<SupabaseAuthUser> = { _, _, _, _ ->
            ProviderResult.Failure(ProviderFailureKind.UNREACHABLE, "network_error", IOException("Supabase down"))
        }
        var onSupabaseReset: suspend (String) -> ProviderResult<Unit> = { ProviderResult.Success(Unit) }
        var onSupabaseReauth: suspend (String) -> ProviderResult<Unit> = { ProviderResult.Success(Unit) }
        var onSupabaseUpdatePassword: suspend (String) -> ProviderResult<Unit> = { ProviderResult.Success(Unit) }
        var onSupabaseDelete: suspend () -> ProviderResult<Unit> = {
            supabaseUser = null
            ProviderResult.Success(Unit)
        }

        override fun currentFirebaseUser(): FirebaseUserRecord? = firebaseUser
        override fun currentSupabaseUser(): SupabaseAuthUser? = supabaseUser
        override fun isSupabaseConfigured(): Boolean = supabaseConfigured
        override fun isSupabaseGoogleSession(): Boolean = supabaseGoogleSession
        override suspend fun restoreSupabaseSession(): SupabaseAuthUser? = supabaseUser

        override suspend fun firebaseCreateUser(email: String, password: String): ProviderResult<FirebaseUserRecord> {
            fbCreateEmails.add(email)
            return onFirebaseCreateUser(email, password)
        }

        override suspend fun firebaseSendEmailVerification(): ProviderResult<Unit> {
            fbVerificationEmailCount += 1
            return onFirebaseSendVerification()
        }

        override suspend fun firebaseReloadCurrentUser(): ProviderResult<FirebaseUserRecord?> = onFirebaseReload()

        override suspend fun firebaseSignInWithEmail(email: String, password: String): ProviderResult<FirebaseUserRecord> {
            fbSignInEmails.add(email)
            return onFirebaseSignIn(email, password)
        }

        override suspend fun firebaseSignInWithGoogleIdToken(idToken: String): ProviderResult<FirebaseUserRecord> {
            googleFbTokenCalls.add(idToken)
            return onFirebaseGoogle(idToken)
        }

        override suspend fun firebaseSendPasswordResetEmail(email: String): ProviderResult<Unit> {
            fbResetEmails.add(email)
            return onFirebaseReset(email)
        }

        override suspend fun firebaseReauthenticate(email: String, password: String): ProviderResult<Unit> =
            onFirebaseReauth(email, password)

        override suspend fun firebaseUpdatePassword(
            email: String?,
            currentPassword: String?,
            newPassword: String
        ): ProviderResult<Unit> {
            fbPasswordUpdates.add(newPassword)
            return onFirebaseUpdatePassword(email, currentPassword, newPassword)
        }

        override suspend fun firebaseUpdateDisplayName(displayName: String): ProviderResult<Unit> =
            ProviderResult.Success(Unit)

        override suspend fun firebaseSignOut() {
            fbSignOutCount += 1
            firebaseUser = null
        }

        override suspend fun firebaseDeleteCurrentUser(email: String?, password: String?): ProviderResult<Unit> {
            fbDeleteCount += 1
            return onFirebaseDelete(email, password)
        }

        override suspend fun supabaseSignUpWithEmail(
            email: String,
            password: String,
            displayName: String
        ): ProviderResult<SupabaseAuthUser> = onSupabaseSignUp(email, password, displayName)

        override suspend fun supabaseSignInWithEmail(email: String, password: String): ProviderResult<SupabaseAuthUser> {
            supaSignInEmails.add(email)
            return onSupabaseSignIn(email, password)
        }

        override suspend fun supabaseSignInWithUsername(
            username: String,
            password: String
        ): ProviderResult<SupabaseAuthUser> =
            ProviderResult.Failure(ProviderFailureKind.INVALID_CREDENTIALS, "invalid_credentials", IllegalArgumentException("Bad"))

        override suspend fun supabaseVerifyEmailCode(email: String, code: String): ProviderResult<SupabaseAuthUser> =
            ProviderResult.Success(
                SupabaseAuthUser(id = "supa-$email", email = email, displayName = "EchoTalker").also { supabaseUser = it }
            )

        override suspend fun supabaseResendEmailCode(email: String): ProviderResult<Unit> = ProviderResult.Success(Unit)

        override suspend fun supabaseSyncAccountFromFirebase(email: String, password: String): ProviderResult<Unit> {
            syncAccountCalls.add(email to password)
            return onSupabaseSyncAccount(email, password)
        }

        override suspend fun supabaseSignInWithGoogleIdToken(
            idToken: String,
            fallbackEmail: String?,
            fallbackName: String?,
            rawNonce: String?
        ): ProviderResult<SupabaseAuthUser> {
            googleSupaTokenCalls.add(idToken)
            return onSupabaseGoogle(idToken, fallbackEmail, fallbackName, rawNonce)
        }

        override suspend fun supabaseSendPasswordResetForIdentifier(identifier: String): ProviderResult<Unit> {
            supaResetIdentifiers.add(identifier)
            return onSupabaseReset(identifier)
        }

        override suspend fun supabaseReauthenticate(password: String): ProviderResult<Unit> = onSupabaseReauth(password)

        override suspend fun supabaseUpdatePassword(newPassword: String): ProviderResult<Unit> {
            supaPasswordUpdates.add(newPassword)
            return onSupabaseUpdatePassword(newPassword)
        }

        override suspend fun supabaseUpdateEmail(newEmail: String): ProviderResult<Unit> = ProviderResult.Success(Unit)
        override suspend fun supabaseResendEmailChange(newEmail: String): ProviderResult<Unit> = ProviderResult.Success(Unit)
        override suspend fun supabaseSignOut() {
            supaSignOutCount += 1
            supabaseUser = null
        }

        override suspend fun supabaseDeleteAccountOnServer(): ProviderResult<Unit> {
            supaDeleteCount += 1
            return onSupabaseDelete()
        }

        override suspend fun checkAndReactivateAccount(): Result<Boolean> = Result.success(false)
    }

    @Before
    fun setUp() {
        RobolectricTestCleanup.setUpDeterministicTest(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        LastSignedInEmailStore.clear(context)
        SessionOwnerStore(context).clear()
        fakeBackend = FakeAuthBackendBridge()
        AuthManager.getInstance(context).setBackendForTesting(fakeBackend)
    }

    @After
    fun tearDown() {
        LastSignedInEmailStore.clear(context)
        SessionOwnerStore(context).clear()
        RobolectricTestCleanup.tearDownDeterministicTest(testDispatcher)
    }

    @Test
    fun providerTimeoutConstantIsTenSeconds() {
        assertEquals(10_000L, AuthConstants.PROVIDER_TIMEOUT_MS)
    }

    @Test
    fun signUp_createsFirebase_sendsVerification_andSyncsOnVerifiedCheck() = runTest(testDispatcher) {
        val mgr = AuthManager.getInstance(context)

        val step1 = mgr.signUpAccountStep1Detailed("  NewUser@Example.COM ", "SecretPass1!")
        assertTrue(step1.isSuccess)
        assertEquals(listOf("newuser@example.com"), fakeBackend.fbCreateEmails)
        assertEquals(1, fakeBackend.fbVerificationEmailCount)
        assertTrue(mgr.pendingEmailVerification.value?.isFirebaseLink == true)
        assertEquals("newuser@example.com", mgr.pendingEmailVerification.value?.email)

        // Not verified yet -> fails cleanly and keeps verification prompt
        val notVerified = mgr.verifyFirebaseEmailVerifiedAndSync()
        assertTrue(notVerified.isFailure)
        assertTrue(mgr.pendingEmailVerification.value != null)

        // Mark verified -> sync-account -> Supabase sign-in succeeds
        fakeBackend.firebaseUser = fakeBackend.firebaseUser!!.copy(emailVerified = true)
        fakeBackend.onSupabaseSignIn = { email, _ ->
            val u = SupabaseAuthUser("supa-uid-1", email, "New User")
            fakeBackend.supabaseUser = u
            ProviderResult.Success(u)
        }

        val synced = mgr.verifyFirebaseEmailVerifiedAndSync()
        assertTrue(synced.isSuccess)
        assertEquals("supa-uid-1", synced.getOrNull())
        assertEquals(listOf("newuser@example.com" to "SecretPass1!"), fakeBackend.syncAccountCalls)
        assertTrue(mgr.isSignedIn.value)
        assertNull(mgr.pendingEmailVerification.value)
        assertEquals("newuser@example.com", LastSignedInEmailStore.get(context))
    }

    @Test
    fun signUp_existingFirebaseEmailRoutesToSignIn_andOtherFirebaseErrorFallsBackToSupabase() = runTest(testDispatcher) {
        val mgr = AuthManager.getInstance(context)

        // Case A: email_already_in_use runs Sign In directly
        fakeBackend.onFirebaseCreateUser = { _, _ ->
            ProviderResult.Failure(ProviderFailureKind.EMAIL_ALREADY_IN_USE, "email_already_in_use", IllegalStateException("exists"))
        }
        fakeBackend.onFirebaseSignIn = { email, _ ->
            val fb = FirebaseUserRecord("fb-existing", email, "Existing", emailVerified = true)
            fakeBackend.firebaseUser = fb
            ProviderResult.Success(fb)
        }
        fakeBackend.onSupabaseSignIn = { email, _ ->
            val supa = SupabaseAuthUser("supa-existing", email, "Existing")
            fakeBackend.supabaseUser = supa
            ProviderResult.Success(supa)
        }
        val existingOutcome = mgr.signUpAccountStep1Detailed("Existing@Example.com", "SecretPass1!")
        assertTrue(existingOutcome.isSuccess)
        assertTrue(existingOutcome.getOrThrow().resolvedViaExistingSignIn)
        assertEquals("supa-existing", existingOutcome.getOrThrow().userId)

        // Reset session, Case B: other Firebase failure falls back to Supabase sign-up
        mgr.performFullLogout(context, clearUserLocalData = true)
        fakeBackend.onFirebaseCreateUser = { _, _ ->
            ProviderResult.Failure(ProviderFailureKind.UNREACHABLE, "network_error", IOException("Firebase down"))
        }
        val fallbackOutcome = mgr.signUpAccountStep1Detailed("Fallback@Example.com", "SecretPass1!")
        assertTrue(fallbackOutcome.isSuccess)
        assertTrue(mgr.pendingEmailVerification.value?.codeRequired == true)
        assertFalse(mgr.pendingEmailVerification.value!!.isFirebaseLink)
    }

    @Test
    fun signIn_firebaseVerified_missingInSupabase_callsSyncAccountAndRetriesSupabase() = runTest(testDispatcher) {
        val mgr = AuthManager.getInstance(context)
        var supaAttempts = 0
        fakeBackend.onFirebaseSignIn = { email, _ ->
            val fb = FirebaseUserRecord("fb-123", email, "Alice", emailVerified = true)
            fakeBackend.firebaseUser = fb
            ProviderResult.Success(fb)
        }
        fakeBackend.onSupabaseSignIn = { email, _ ->
            supaAttempts += 1
            if (supaAttempts == 1) {
                ProviderResult.Failure(ProviderFailureKind.INVALID_CREDENTIALS, "invalid_credentials", IllegalArgumentException("No account"))
            } else {
                val u = SupabaseAuthUser("supa-synced-1", email, "Alice")
                fakeBackend.supabaseUser = u
                ProviderResult.Success(u)
            }
        }

        val res = mgr.signInWithIdentifier("  ALICE@Example.com ", "Pass1234!")
        assertTrue(res.isSuccess)
        assertEquals("supa-synced-1", res.getOrNull())
        assertEquals(2, supaAttempts)
        assertEquals(listOf("alice@example.com" to "Pass1234!"), fakeBackend.syncAccountCalls)
    }

    @Test
    fun signIn_firebaseUnverified_letsOldSupabaseUserIn_orShowsCheckEmailIfRejected() = runTest(testDispatcher) {
        val mgr = AuthManager.getInstance(context)
        fakeBackend.onFirebaseSignIn = { email, _ ->
            ProviderResult.Success(FirebaseUserRecord("fb-u1", email, "Bob", emailVerified = false))
        }
        fakeBackend.onSupabaseSignIn = { email, _ ->
            val u = SupabaseAuthUser("supa-old-bob", email, "Bob")
            fakeBackend.supabaseUser = u
            ProviderResult.Success(u)
        }
        val oldSupaWorks = mgr.signInWithIdentifier("bob@example.com", "Pass1234!")
        assertTrue(oldSupaWorks.isSuccess)
        assertEquals("supa-old-bob", oldSupaWorks.getOrNull())

        mgr.performFullLogout(context, clearUserLocalData = true)
        fakeBackend.onSupabaseSignIn = { _, _ ->
            ProviderResult.Failure(ProviderFailureKind.INVALID_CREDENTIALS, "invalid_credentials", IllegalArgumentException("Bad"))
        }
        val unverifiedBlocked = mgr.signInWithIdentifier("bob@example.com", "Pass1234!")
        assertTrue(unverifiedBlocked.isFailure)
        assertTrue(unverifiedBlocked.exceptionOrNull() is CheckEmailRequiredException)
        assertTrue(mgr.pendingEmailVerification.value?.isFirebaseLink == true)
    }

    @Test
    fun signIn_firebaseFails_supabaseWorks_letsUserInAndQuietlyCreatesFirebase() = runTest(testDispatcher) {
        val mgr = AuthManager.getInstance(context)
        fakeBackend.onFirebaseSignIn = { _, _ ->
            ProviderResult.Failure(ProviderFailureKind.UNREACHABLE, "network_error", IOException("Firebase outage"))
        }
        fakeBackend.onSupabaseSignIn = { email, _ ->
            val u = SupabaseAuthUser("supa-legacy-77", email, "Legacy User")
            fakeBackend.supabaseUser = u
            ProviderResult.Success(u)
        }

        val res = mgr.signInWithIdentifier("legacy@example.com", "LegacyPass1!")
        assertTrue(res.isSuccess)
        assertEquals("supa-legacy-77", res.getOrNull())
        mgr.awaitBackgroundSyncForTesting()
        assertEquals(listOf("legacy@example.com"), fakeBackend.fbCreateEmails)
        assertEquals(1, fakeBackend.fbVerificationEmailCount)
    }

    @Test
    fun signIn_wrongPasswordOnlyWhenBothReject_andUnreachableShowsRetry() = runTest(testDispatcher) {
        val mgr = AuthManager.getInstance(context)

        fakeBackend.onFirebaseSignIn = { _, _ ->
            ProviderResult.Failure(ProviderFailureKind.INVALID_CREDENTIALS, "wrong_password", IllegalArgumentException("Wrong"))
        }
        fakeBackend.onSupabaseSignIn = { _, _ ->
            ProviderResult.Failure(ProviderFailureKind.INVALID_CREDENTIALS, "invalid_credentials", IllegalArgumentException("Wrong"))
        }
        val bothReject = mgr.signInWithIdentifier("user@example.com", "WrongPass9!")
        assertTrue(bothReject.isFailure)
        assertEquals(AuthConstants.WRONG_EMAIL_OR_PASSWORD, bothReject.exceptionOrNull()?.message)

        fakeBackend.onFirebaseSignIn = { _, _ ->
            ProviderResult.Failure(ProviderFailureKind.UNREACHABLE, "network_error", IOException("Offline"))
        }
        fakeBackend.onSupabaseSignIn = { _, _ ->
            ProviderResult.Failure(ProviderFailureKind.UNREACHABLE, "network_error", IOException("Offline"))
        }
        val bothUnreachable = mgr.signInWithIdentifier("user@example.com", "AnyPass9!")
        assertTrue(bothUnreachable.isFailure)
        assertTrue(bothUnreachable.exceptionOrNull() is ProvidersUnreachableException)
    }

    @Test
    fun signIn_firebaseVerified_supabaseUnreachable_entersDegradedMode_keepsPasswordInMemoryOnly_andRetries() = runTest(testDispatcher) {
        val mgr = AuthManager.getInstance(context)
        val secretPass = "VerySecretDegraded99!"
        fakeBackend.onFirebaseSignIn = { email, _ ->
            val fb = FirebaseUserRecord("fb-deg-9", email, "Degraded User", emailVerified = true)
            fakeBackend.firebaseUser = fb
            ProviderResult.Success(fb)
        }
        fakeBackend.onSupabaseSignIn = { _, _ ->
            ProviderResult.Failure(ProviderFailureKind.UNREACHABLE, "network_error", IOException("Supabase outage"))
        }

        val degradedRes = mgr.signInWithIdentifier("degraded@example.com", secretPass)
        assertTrue(degradedRes.isSuccess)
        assertTrue(mgr.isSignedIn.value)
        assertTrue(mgr.isDegradedReconnecting.value)
        assertTrue(mgr.hasInMemoryDegradedCredentials())

        // Verify password was NEVER persisted to SharedPreferences
        val lastEmailPrefs = context.getSharedPreferences("echotalk_auth_last_email_prefs", Context.MODE_PRIVATE).all.toString()
        assertFalse(lastEmailPrefs.contains(secretPass))

        // Recover Supabase -> retry from memory clears degraded state and clears in-memory password
        fakeBackend.onSupabaseSignIn = { email, _ ->
            val u = SupabaseAuthUser("supa-recovered-9", email, "Degraded User")
            fakeBackend.supabaseUser = u
            ProviderResult.Success(u)
        }
        assertTrue(mgr.retrySupabaseSyncFromMemory())
        assertFalse(mgr.isDegradedReconnecting.value)
        assertFalse(mgr.hasInMemoryDegradedCredentials())
        assertEquals("supa-recovered-9", mgr.resolveActiveUserId())
    }

    @Test
    fun signIn_providerTimeoutTriggersFallbackWhenFirebaseHangs() = runTest(testDispatcher) {
        val mgr = AuthManager.getInstance(context)
        mgr.providerTimeoutMsForTesting = 40L
        fakeBackend.onFirebaseSignIn = { email, _ ->
            delay(500L)
            ProviderResult.Success(FirebaseUserRecord("fb-late", email, "Late", emailVerified = true))
        }
        fakeBackend.onSupabaseSignIn = { email, _ ->
            val u = SupabaseAuthUser("supa-fast", email, "Fast")
            fakeBackend.supabaseUser = u
            ProviderResult.Success(u)
        }

        val res = mgr.signInWithIdentifier("timeout@example.com", "SecretPass1!")
        assertTrue(res.isSuccess)
        assertEquals("supa-fast", res.getOrNull())
    }

    @Test
    fun forgotPassword_callsFirebasePrimary_andAlternateCallsSupabase() = runTest(testDispatcher) {
        val mgr = AuthManager.getInstance(context)

        val primary = mgr.sendPasswordResetForIdentifier("  ResetMe@Example.COM ")
        assertTrue(primary.isSuccess)
        assertEquals(listOf("resetme@example.com"), fakeBackend.fbResetEmails)
        assertTrue(fakeBackend.supaResetIdentifiers.isEmpty())

        val alternate = mgr.sendPasswordResetAlternate("  ResetMe@Example.COM ")
        assertTrue(alternate.isSuccess)
        assertEquals(listOf("resetme@example.com"), fakeBackend.supaResetIdentifiers)
    }

    @Test
    fun googleSignIn_sendsSameTokenToBoth_survivesSingleFailure_andFailsIfBothFail() = runTest(testDispatcher) {
        val mgr = AuthManager.getInstance(context)

        // Supabase fails, Firebase succeeds -> user enters app cleanly
        fakeBackend.onFirebaseGoogle = { _ ->
            val fb = FirebaseUserRecord("fb-g-1", "guser@example.com", "Google User", emailVerified = true, providerIds = listOf("google.com"))
            fakeBackend.firebaseUser = fb
            ProviderResult.Success(fb)
        }
        fakeBackend.onSupabaseGoogle = { _, _, _, _ ->
            ProviderResult.Failure(ProviderFailureKind.UNREACHABLE, "network_error", IOException("Supa down"))
        }
        val fbOnly = mgr.exchangeGoogleIdTokenWithBothProviders("tok-1", "guser@example.com", "Google User")
        assertTrue(fbOnly.isSuccess)
        assertEquals(listOf("tok-1"), fakeBackend.googleFbTokenCalls)
        assertEquals(listOf("tok-1"), fakeBackend.googleSupaTokenCalls)
        assertTrue(mgr.isDegradedReconnecting.value)

        // Both fail -> fails cleanly
        mgr.performFullLogout(context, clearUserLocalData = true)
        fakeBackend.onFirebaseGoogle = { _ ->
            ProviderResult.Failure(ProviderFailureKind.UNREACHABLE, "network_error", IOException("FB down"))
        }
        val bothFail = mgr.exchangeGoogleIdTokenWithBothProviders("tok-2", "guser@example.com", "Google User")
        assertTrue(bothFail.isFailure)
        assertFalse(mgr.isSignedIn.value)
    }

    @Test
    fun settingsActions_updateBothPasswords_signOutBoth_andDeleteAccountClearsBothAndSavedEmail() = runTest(testDispatcher) {
        val mgr = AuthManager.getInstance(context)
        fakeBackend.firebaseUser = FirebaseUserRecord("fb-acct-1", "acct@example.com", "Acct", emailVerified = true, providerIds = listOf("password"))
        fakeBackend.supabaseUser = SupabaseAuthUser("supa-acct-1", "acct@example.com", "Acct")
        LastSignedInEmailStore.save(context, "acct@example.com")

        val pwRes = mgr.changePasswordVerified("OldPass1!", "NewStrongPass2!", "NewStrongPass2!")
        assertTrue(pwRes.isSuccess)
        assertEquals(listOf("NewStrongPass2!"), fakeBackend.supaPasswordUpdates)
        assertEquals(listOf("NewStrongPass2!"), fakeBackend.fbPasswordUpdates)

        val logoutRes = mgr.performFullLogout(context, clearUserLocalData = true)
        assertTrue(logoutRes.isSuccess)
        assertTrue(fakeBackend.fbSignOutCount >= 1)
        assertTrue(fakeBackend.supaSignOutCount >= 1)
        // Last email remains pre-filled after sign-out
        assertEquals("acct@example.com", LastSignedInEmailStore.get(context))

        // Delete account removes from both providers and wipes last saved email
        fakeBackend.firebaseUser = FirebaseUserRecord("fb-acct-1", "acct@example.com", "Acct", emailVerified = true, providerIds = listOf("password"))
        fakeBackend.supabaseUser = SupabaseAuthUser("supa-acct-1", "acct@example.com", "Acct")
        val delRes = mgr.deleteAccountPermanentlySuspend(context, password = "NewStrongPass2!", activity = null)
        assertTrue(delRes.isSuccess)
        assertEquals(1, fakeBackend.supaDeleteCount)
        assertEquals(1, fakeBackend.fbDeleteCount)
        assertEquals("", LastSignedInEmailStore.get(context))
    }

    @Test
    fun coldStart_withoutSupabaseSessionOpensSignInWithLastEmailPrefilled() {
        LastSignedInEmailStore.save(context, "remembered@example.com")
        // Cached Firebase user alone does NOT bypass sign-in when Supabase session is absent
        fakeBackend.firebaseUser = FirebaseUserRecord("fb-only", "remembered@example.com", "Remembered", emailVerified = true)
        fakeBackend.supabaseUser = null

        val onboarding = OnboardingManager.getInstance(context)
        onboarding.evaluateOnboarding()
        assertTrue(onboarding.state.value is OnboardingState.AuthenticationRequired)

        val vm = AuthViewModel(ApplicationProvider.getApplicationContext(), androidx.lifecycle.SavedStateHandle())
        assertEquals("remembered@example.com", vm.uiState.value.identifier)
    }

    @Test
    fun duplicateInFlightTapIsIgnoredWhileRequestRunning() = runTest(testDispatcher) {
        val mgr = AuthManager.getInstance(context)
        val gate = CompletableDeferred<Unit>()
        var firebaseCalls = 0
        fakeBackend.onFirebaseSignIn = { email, _ ->
            firebaseCalls += 1
            gate.await()
            val fb = FirebaseUserRecord("fb-dup", email, "Dup", emailVerified = true)
            fakeBackend.firebaseUser = fb
            ProviderResult.Success(fb)
        }
        fakeBackend.onSupabaseSignIn = { email, _ ->
            val u = SupabaseAuthUser("supa-dup", email, "Dup")
            fakeBackend.supabaseUser = u
            ProviderResult.Success(u)
        }

        val first = async(testDispatcher) { mgr.signInWithIdentifier("dup@example.com", "SecretPass1!") }
        val second = async(testDispatcher) { mgr.signInWithIdentifier("dup@example.com", "SecretPass1!") }

        val secondResult = second.await()
        assertTrue(secondResult.isFailure)
        assertTrue(secondResult.exceptionOrNull() is AuthInFlightException)

        gate.complete(Unit)
        val firstResult = first.await()
        assertTrue(firstResult.isSuccess)
        assertEquals(1, firebaseCalls)
    }
}
