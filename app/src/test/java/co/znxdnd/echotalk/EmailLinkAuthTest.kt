package co.znxdnd.echotalk

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.auth.EmailLinkAuthManager
import co.znxdnd.echotalk.auth.EmailLinkGateway
import co.znxdnd.echotalk.auth.EmailLinkMode
import co.znxdnd.echotalk.auth.EmailLinkPromptState
import co.znxdnd.echotalk.auth.EmailLinkUserSnapshot
import co.znxdnd.echotalk.ui.components.EmailLinkCompleteDialog
import co.znxdnd.echotalk.ui.components.EmailLinkSendDialog
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import com.google.firebase.auth.FirebaseAuthException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EmailLinkAuthTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = RobolectricTestCleanup.createTestDispatcher()
    private lateinit var context: Context
    private lateinit var manager: EmailLinkAuthManager
    private lateinit var fakeGateway: FakeEmailLinkGateway

    @Before
    fun setUp() {
        RobolectricTestCleanup.setUpDeterministicTest(testDispatcher)
        EmailLinkAuthManager.resetForTesting()
        context = ApplicationProvider.getApplicationContext()
        manager = EmailLinkAuthManager.getInstance(context)
        fakeGateway = FakeEmailLinkGateway()
        manager.gatewayForTesting = fakeGateway
    }

    @After
    fun tearDown() {
        EmailLinkAuthManager.resetForTesting()
        RobolectricTestCleanup.tearDownDeterministicTest(testDispatcher)
    }

    @Test
    fun sendSignInLink_validatesInputsAndSavesNormalizedEmail() = runBlocking {
        // Invalid email rejected
        val invalidEmail = manager.sendSignInLink("not-an-email")
        assertTrue(invalidEmail.isFailure)
        assertTrue(invalidEmail.exceptionOrNull()?.message?.contains("valid email", ignoreCase = true) == true)
        assertEquals(0, fakeGateway.sendCalls)

        // Non-HTTPS continue URL rejected
        val httpUrl = manager.sendSignInLink(
            rawEmail = "alice@example.com",
            continueUrl = "http://gen-lang-client-0040569582.firebaseapp.com/__/auth/action"
        )
        assertTrue(httpUrl.isFailure)
        assertTrue(httpUrl.exceptionOrNull()?.message?.contains("HTTPS", ignoreCase = true) == true)
        assertEquals(0, fakeGateway.sendCalls)

        // Continue URL embedding user email rejected (PII leak protection)
        val piiUrl = manager.sendSignInLink(
            rawEmail = "Alice@Example.com",
            continueUrl = "https://gen-lang-client-0040569582.firebaseapp.com/__/auth/action?email=alice@example.com"
        )
        assertTrue(piiUrl.isFailure)
        assertTrue(piiUrl.exceptionOrNull()?.message?.contains("email", ignoreCase = true) == true)
        assertEquals(0, fakeGateway.sendCalls)

        // Valid request saves normalized pending email locally
        val now = 1_700_000_000_000L
        val success = manager.sendSignInLink(rawEmail = "  Alice@Example.COM ", nowMs = now)
        assertTrue(success.isSuccess)
        assertEquals(1, fakeGateway.sendCalls)
        assertEquals("alice@example.com", fakeGateway.lastSentEmail)
        assertEquals(EmailLinkAuthManager.DEFAULT_CONTINUE_URL, fakeGateway.lastContinueUrl)
        assertEquals("alice@example.com", manager.readValidPendingEmail(now + 1_000L))
    }

    @Test
    fun sendSignInLink_mapsOperationNotAllowedToConsoleGuidance() = runBlocking {
        fakeGateway.sendResult = Result.failure(
            FirebaseAuthException("ERROR_OPERATION_NOT_ALLOWED", "Email link disabled")
        )
        val result = manager.sendSignInLink("alice@example.com")
        assertTrue(result.isFailure)
        val msg = result.exceptionOrNull()?.message.orEmpty()
        assertTrue("Expected Firebase Console guidance, got: $msg", msg.contains("Firebase Console"))
        assertTrue("Expected passwordless guidance, got: $msg", msg.contains("Email link"))
        assertNull(manager.readValidPendingEmail())
    }

    @Test
    fun captureIncomingIntent_handlesNonLinkSameDeviceCrossDeviceAndExpiry() {
        val now = 1_700_000_000_000L
        val validLink =
            "https://gen-lang-client-0040569582.firebaseapp.com/__/auth/action?mode=signIn&oobCode=abc123&email=spoofed@evil.test"
        fakeGateway.validLinks.add(validLink)

        // Non-email-link intent is ignored
        val ignoredIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://echotalk.example/chat"))
        assertFalse(manager.captureIncomingIntent(ignoredIntent, now))
        assertEquals(EmailLinkPromptState.Idle, manager.promptState.value)

        // Cross-device (no pending email): must require explicit confirmation and never trust query email
        val validIntent = Intent(Intent.ACTION_VIEW, Uri.parse(validLink))
        assertTrue(manager.captureIncomingIntent(validIntent, now))
        val crossDevice = manager.promptState.value as EmailLinkPromptState.NeedsEmailConfirmation
        assertEquals(validLink, crossDevice.emailLink)
        assertFalse(crossDevice.isSignedInForLinkOrReauth)

        // Same-device within 1h TTL: prefills stored normalized email (not query param)
        manager.savePendingEmail("real.user@example.com", now)
        fakeGateway.signedIn = true
        assertTrue(manager.captureIncomingIntent(validIntent, now + 60_000L))
        val sameDevice = manager.promptState.value as EmailLinkPromptState.ReadyToComplete
        assertEquals("real.user@example.com", sameDevice.prefilledEmail)
        assertTrue(sameDevice.isSignedInForLinkOrReauth)

        // Expired pending email (> 1h TTL): wiped and requires explicit confirmation
        assertTrue(
            manager.captureIncomingIntent(
                validIntent,
                now + EmailLinkAuthManager.PENDING_EMAIL_TTL_MS + 1L
            )
        )
        val expired = manager.promptState.value as EmailLinkPromptState.NeedsEmailConfirmation
        assertEquals(validLink, expired.emailLink)
        assertNull(manager.readValidPendingEmail(now + EmailLinkAuthManager.PENDING_EMAIL_TTL_MS + 1L))
    }

    @Test
    fun completeEmailLinkAction_routesSignInLinkAndReauthAndClearsPendingEmail() = runBlocking {
        val link = "https://gen-lang-client-0040569582.firebaseapp.com/__/auth/action?mode=signIn&oobCode=xyz"
        fakeGateway.validLinks.add(link)
        val now = 1_700_000_000_000L

        // Invalid link rejected safely
        val invalid = manager.completeEmailLinkAction(
            rawEmail = "alice@example.com",
            emailLink = "https://evil.example/fake",
            mode = EmailLinkMode.SIGN_IN
        )
        assertTrue(invalid.isFailure)

        // SIGN_IN clears pending email and resets prompt state
        manager.savePendingEmail("alice@example.com", now)
        manager.captureIncomingLink(link, now)
        val signIn = manager.completeEmailLinkAction("alice@example.com", link, EmailLinkMode.SIGN_IN)
        assertTrue(signIn.isSuccess)
        assertEquals("uid-signin", signIn.getOrThrow().uid)
        assertEquals(1, fakeGateway.signInCalls)
        assertNull(manager.readValidPendingEmail(now))
        assertEquals(EmailLinkPromptState.Idle, manager.promptState.value)

        // LINK_ACCOUNT routes to gateway.linkWithEmailLink
        manager.savePendingEmail("alice@example.com", now)
        val linked = manager.completeEmailLinkAction("alice@example.com", link, EmailLinkMode.LINK_ACCOUNT)
        assertTrue(linked.isSuccess)
        assertEquals("uid-link", linked.getOrThrow().uid)
        assertEquals(1, fakeGateway.linkCalls)
        assertNull(manager.readValidPendingEmail(now))

        // REAUTHENTICATE routes to gateway.reauthenticateWithEmailLink
        manager.savePendingEmail("alice@example.com", now)
        val reauth = manager.completeEmailLinkAction("alice@example.com", link, EmailLinkMode.REAUTHENTICATE)
        assertTrue(reauth.isSuccess)
        assertEquals("uid-reauth", reauth.getOrThrow().uid)
        assertEquals(1, fakeGateway.reauthCalls)
        assertNull(manager.readValidPendingEmail(now))
    }

    @Test
    fun emailLinkSendDialog_showsSecurityNoteValidTargetsAndSendsEmail() {
        var sentEmail: String? = null
        var dismissed = false

        composeRule.setContent {
            EchoTalkTheme {
                EmailLinkSendDialog(
                    initialEmail = "",
                    isSending = false,
                    statusMessage = "Check your inbox.",
                    errorMessage = null,
                    onSendLink = { sentEmail = it },
                    onDismiss = { dismissed = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("email_link_send_input").assertIsDisplayed()
        composeRule.onNodeWithTag("email_link_send_status").assertIsDisplayed()
        composeRule.onNodeWithTag("email_link_send_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Your email stays on this device only and is never placed inside the link URL.")
            .assertIsDisplayed()

        composeRule.onNodeWithTag("email_link_send_input").performTextInput("alice@example.com")
        composeRule.onNodeWithTag("email_link_send_button").performClick()
        assertEquals("alice@example.com", sentEmail)

        composeRule.onNodeWithText("Close").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun emailLinkCompleteDialog_showsModeChipsWhenSignedInAndConfirmsSelectedMode() {
        var capturedEmail: String? = null
        var capturedLink: String? = null
        var capturedMode: EmailLinkMode? = null
        val link = "https://gen-lang-client-0040569582.firebaseapp.com/__/auth/action?mode=signIn&oobCode=123"

        composeRule.setContent {
            EchoTalkTheme {
                EmailLinkCompleteDialog(
                    promptState = EmailLinkPromptState.ReadyToComplete(
                        emailLink = link,
                        prefilledEmail = "alice@example.com",
                        isSignedInForLinkOrReauth = true
                    ),
                    isBusy = false,
                    errorMessage = null,
                    onConfirm = { email, emailLink, mode ->
                        capturedEmail = email
                        capturedLink = emailLink
                        capturedMode = mode
                    },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("email_link_mode_sign_in").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("email_link_mode_link").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("email_link_mode_reauth").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("email_link_complete_button").assertHeightIsAtLeast(48.dp)

        composeRule.onNodeWithTag("email_link_mode_link").performClick()
        composeRule.onNodeWithTag("email_link_complete_button").performClick()

        assertEquals("alice@example.com", capturedEmail)
        assertEquals(link, capturedLink)
        assertEquals(EmailLinkMode.LINK_ACCOUNT, capturedMode)
    }

    @Test
    fun emailLinkCompleteDialog_hidesModeChipsWhenSignedOutCrossDevice() {
        val link = "https://gen-lang-client-0040569582.firebaseapp.com/__/auth/action?mode=signIn&oobCode=456"
        var capturedMode: EmailLinkMode? = null

        composeRule.setContent {
            EchoTalkTheme {
                EmailLinkCompleteDialog(
                    promptState = EmailLinkPromptState.NeedsEmailConfirmation(
                        emailLink = link,
                        reason = "Confirm the email address that received this link before continuing.",
                        isSignedInForLinkOrReauth = false
                    ),
                    isBusy = false,
                    errorMessage = "Link expired.",
                    onConfirm = { _, _, mode -> capturedMode = mode },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("email_link_confirm_input").assertIsDisplayed()
        composeRule.onNodeWithTag("email_link_complete_error").assertIsDisplayed()
        composeRule.onNodeWithTag("email_link_mode_link").assertDoesNotExist()
        composeRule.onNodeWithTag("email_link_mode_reauth").assertDoesNotExist()

        composeRule.onNodeWithTag("email_link_confirm_input").performTextInput("bob@example.com")
        composeRule.onNodeWithTag("email_link_complete_button").performClick()
        assertEquals(EmailLinkMode.SIGN_IN, capturedMode)
    }

    private class FakeEmailLinkGateway : EmailLinkGateway {
        var signedIn = false
        val validLinks = mutableSetOf<String>()
        var sendCalls = 0
        var signInCalls = 0
        var linkCalls = 0
        var reauthCalls = 0
        var lastSentEmail: String? = null
        var lastContinueUrl: String? = null
        var sendResult: Result<Unit> = Result.success(Unit)

        override fun hasCurrentUser(): Boolean = signedIn

        override fun isSignInWithEmailLink(link: String): Boolean = validLinks.contains(link)

        override suspend fun sendSignInLink(
            email: String,
            continueUrl: String,
            packageName: String,
            installIfNotAvailable: Boolean,
            minimumVersion: String?,
            linkDomain: String?
        ): Result<Unit> {
            sendCalls++
            lastSentEmail = email
            lastContinueUrl = continueUrl
            return sendResult
        }

        override suspend fun signInWithEmailLink(
            email: String,
            emailLink: String
        ): Result<EmailLinkUserSnapshot> {
            signInCalls++
            return Result.success(EmailLinkUserSnapshot("uid-signin", email, true))
        }

        override suspend fun linkWithEmailLink(
            email: String,
            emailLink: String
        ): Result<EmailLinkUserSnapshot> {
            linkCalls++
            return Result.success(EmailLinkUserSnapshot("uid-link", email, true))
        }

        override suspend fun reauthenticateWithEmailLink(
            email: String,
            emailLink: String
        ): Result<EmailLinkUserSnapshot> {
            reauthCalls++
            return Result.success(EmailLinkUserSnapshot("uid-reauth", email, true))
        }
    }
}
