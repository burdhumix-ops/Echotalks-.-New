package co.znxdnd.echotalk

import android.app.Activity
import android.content.Context
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.auth.GoogleAuthGateway
import co.znxdnd.echotalk.auth.GoogleAuthManager
import co.znxdnd.echotalk.auth.GoogleAuthMode
import co.znxdnd.echotalk.auth.GoogleAuthState
import co.znxdnd.echotalk.auth.GoogleAuthUserSnapshot
import co.znxdnd.echotalk.ui.components.GoogleAuthDialog
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import com.google.firebase.auth.FirebaseAuthException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GoogleAuthTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = RobolectricTestCleanup.createTestDispatcher()
    private lateinit var context: Context
    private lateinit var activity: Activity
    private lateinit var manager: GoogleAuthManager
    private lateinit var fakeGateway: FakeGoogleAuthGateway

    @Before
    fun setUp() {
        RobolectricTestCleanup.setUpDeterministicTest(testDispatcher)
        GoogleAuthManager.resetForTesting()
        context = ApplicationProvider.getApplicationContext()
        activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        manager = GoogleAuthManager.getInstance(context)
        fakeGateway = FakeGoogleAuthGateway()
        manager.gatewayForTesting = fakeGateway
    }

    @After
    fun tearDown() {
        GoogleAuthManager.resetForTesting()
        RobolectricTestCleanup.tearDownDeterministicTest(testDispatcher)
    }

    @Test
    fun authenticate_routesSignInLinkAndReauthenticate() = runBlocking {
        // SIGN_IN
        val signIn = manager.authenticate(activity, GoogleAuthMode.SIGN_IN)
        assertTrue(signIn.isSuccess)
        assertEquals("uid-google-signin", signIn.getOrThrow().uid)
        assertEquals(1, fakeGateway.signInCalls)
        val signInState = manager.state.value as GoogleAuthState.Authenticated
        assertEquals(GoogleAuthMode.SIGN_IN, signInState.mode)

        // LINK_ACCOUNT
        val link = manager.authenticate(activity, GoogleAuthMode.LINK_ACCOUNT)
        assertTrue(link.isSuccess)
        assertEquals("uid-google-link", link.getOrThrow().uid)
        assertEquals(1, fakeGateway.linkCalls)

        // REAUTHENTICATE
        val reauth = manager.authenticate(activity, GoogleAuthMode.REAUTHENTICATE)
        assertTrue(reauth.isSuccess)
        assertEquals("uid-google-reauth", reauth.getOrThrow().uid)
        assertEquals(1, fakeGateway.reauthCalls)
    }

    @Test
    fun authenticate_handlesCancellationNoCredentialAndFirebaseErrors() = runBlocking {
        // Cancellation surfaces cleanly with isCancelled = true
        fakeGateway.tokenResult = Result.failure(GetCredentialCancellationException("User cancelled"))
        val cancelled = manager.authenticate(activity, GoogleAuthMode.SIGN_IN)
        assertTrue(cancelled.isFailure)
        val cancelState = manager.state.value as GoogleAuthState.Error
        assertTrue(cancelState.isCancelled)
        assertTrue(cancelState.message.contains("cancelled", ignoreCase = true))

        // No Google account on device
        fakeGateway.tokenResult = Result.failure(NoCredentialException("None"))
        val noCred = manager.authenticate(activity, GoogleAuthMode.SIGN_IN)
        assertTrue(noCred.isFailure)
        val noCredState = manager.state.value as GoogleAuthState.Error
        assertFalse(noCredState.isCancelled)
        assertTrue(noCredState.message.contains("No Google account", ignoreCase = true))

        // ERROR_CREDENTIAL_ALREADY_IN_USE during linking
        fakeGateway.tokenResult = Result.success("fake-google-id-token")
        fakeGateway.linkResult = Result.failure(
            FirebaseAuthException("ERROR_CREDENTIAL_ALREADY_IN_USE", "Already linked")
        )
        val collision = manager.authenticate(activity, GoogleAuthMode.LINK_ACCOUNT)
        assertTrue(collision.isFailure)
        assertTrue(collision.exceptionOrNull()?.message?.contains("already linked", ignoreCase = true) == true)

        // ERROR_OPERATION_NOT_ALLOWED -> Firebase Console guidance
        fakeGateway.signInResult = Result.failure(
            FirebaseAuthException("ERROR_OPERATION_NOT_ALLOWED", "Disabled")
        )
        val disabled = manager.authenticate(activity, GoogleAuthMode.SIGN_IN)
        assertTrue(disabled.isFailure)
        assertTrue(disabled.exceptionOrNull()?.message?.contains("Firebase Console") == true)
    }

    @Test
    fun googleAuthDialog_showsModeChipsWhenSignedInAndDispatchesSelectedMode() {
        var dispatchedMode: GoogleAuthMode? = null

        composeRule.setContent {
            EchoTalkTheme {
                GoogleAuthDialog(
                    state = GoogleAuthState.Idle,
                    isSignedInForLinkOrReauth = true,
                    initialMode = GoogleAuthMode.LINK_ACCOUNT,
                    onContinueWithGoogle = { dispatchedMode = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("google_auth_mode_sign_in").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("google_auth_mode_link").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("google_auth_mode_reauth").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("google_auth_action_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Uses Android Credential Manager. Google ID tokens are never logged.")
            .assertIsDisplayed()

        composeRule.onNodeWithTag("google_auth_mode_reauth").performClick()
        composeRule.onNodeWithTag("google_auth_action_button").performClick()
        assertEquals(GoogleAuthMode.REAUTHENTICATE, dispatchedMode)
    }

    @Test
    fun googleAuthDialog_hidesModeChipsWhenSignedOutAndDisplaysError() {
        composeRule.setContent {
            EchoTalkTheme {
                GoogleAuthDialog(
                    state = GoogleAuthState.Error("Google sign-in was cancelled.", isCancelled = true),
                    isSignedInForLinkOrReauth = false,
                    onContinueWithGoogle = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("google_auth_mode_link").assertDoesNotExist()
        composeRule.onNodeWithTag("google_auth_mode_reauth").assertDoesNotExist()
        composeRule.onNodeWithTag("google_auth_error").assertIsDisplayed()
    }

    private class FakeGoogleAuthGateway : GoogleAuthGateway {
        var signedIn = false
        var signInCalls = 0
        var linkCalls = 0
        var reauthCalls = 0
        var tokenResult: Result<String> = Result.success("fake-google-id-token")
        var signInResult: Result<GoogleAuthUserSnapshot> =
            Result.success(GoogleAuthUserSnapshot("uid-google-signin", "alice@example.com", "Alice"))
        var linkResult: Result<GoogleAuthUserSnapshot> =
            Result.success(GoogleAuthUserSnapshot("uid-google-link", "alice@example.com", "Alice"))
        var reauthResult: Result<GoogleAuthUserSnapshot> =
            Result.success(GoogleAuthUserSnapshot("uid-google-reauth", "alice@example.com", "Alice"))

        override fun hasCurrentUser(): Boolean = signedIn
        override suspend fun requestGoogleIdToken(activity: Activity): Result<String> = tokenResult
        override suspend fun signInWithIdToken(idToken: String): Result<GoogleAuthUserSnapshot> {
            signInCalls++
            return signInResult
        }
        override suspend fun linkWithIdToken(idToken: String): Result<GoogleAuthUserSnapshot> {
            linkCalls++
            return linkResult
        }
        override suspend fun reauthenticateWithIdToken(idToken: String): Result<GoogleAuthUserSnapshot> {
            reauthCalls++
            return reauthResult
        }
    }
}
