package co.znxdnd.echotalk

import android.app.Activity
import android.content.Context
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.auth.PhoneAuthGateway
import co.znxdnd.echotalk.auth.PhoneAuthManager
import co.znxdnd.echotalk.auth.PhoneAuthMode
import co.znxdnd.echotalk.auth.PhoneAuthState
import co.znxdnd.echotalk.auth.PhoneAuthUserSnapshot
import co.znxdnd.echotalk.auth.PhoneVerificationCallbacks
import co.znxdnd.echotalk.ui.components.PhoneAuthDialog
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
class PhoneAuthTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = RobolectricTestCleanup.createTestDispatcher()
    private lateinit var context: Context
    private lateinit var activity: Activity
    private lateinit var manager: PhoneAuthManager
    private lateinit var fakeGateway: FakePhoneAuthGateway

    @Before
    fun setUp() {
        RobolectricTestCleanup.setUpDeterministicTest(testDispatcher)
        PhoneAuthManager.resetForTesting()
        context = ApplicationProvider.getApplicationContext()
        activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        manager = PhoneAuthManager.getInstance(context)
        fakeGateway = FakePhoneAuthGateway()
        manager.gatewayForTesting = fakeGateway
    }

    @After
    fun tearDown() {
        PhoneAuthManager.resetForTesting()
        RobolectricTestCleanup.tearDownDeterministicTest(testDispatcher)
    }

    @Test
    fun normalizeAndValidatePhoneNumber_enforcesE164AndMasksDisplay() {
        assertEquals("+15551234567", PhoneAuthManager.normalizePhoneNumber(" +1 (555) 123-4567 "))
        assertTrue(PhoneAuthManager.isValidPhoneNumber("+1 (555) 123-4567"))
        assertFalse(PhoneAuthManager.isValidPhoneNumber("5551234567")) // missing country code '+'
        assertFalse(PhoneAuthManager.isValidPhoneNumber("+0123456")) // starts with 0
        assertFalse(PhoneAuthManager.isValidPhoneNumber("+12345")) // too short
        assertFalse(PhoneAuthManager.isValidPhoneNumber("+1234567890123456")) // too long (> 15)
        assertEquals("•••• 4567", PhoneAuthManager.maskPhoneNumber("+1 (555) 123-4567"))
    }

    @Test
    fun sendVerificationCode_dispatchesCodeSentAndEnforcesResendCooldown() {
        val now = 1_700_000_000_000L

        // Invalid phone rejected without hitting gateway
        val bad = manager.sendVerificationCode("555-1234", activity, nowMs = now)
        assertTrue(bad.isFailure)
        assertEquals(0, fakeGateway.startCalls)
        assertTrue(manager.state.value is PhoneAuthState.Error)

        // Valid phone triggers onCodeSent with masked number
        fakeGateway.onStart = { _, _, callbacks ->
            callbacks.onCodeSent("verif-id-1", hasResendToken = true)
        }
        val ok = manager.sendVerificationCode("+1 (555) 123-4567", activity, nowMs = now)
        assertTrue(ok.isSuccess)
        assertEquals(1, fakeGateway.startCalls)
        assertEquals("+15551234567", fakeGateway.lastPhoneNumber)
        val sent = manager.state.value as PhoneAuthState.CodeSent
        assertEquals("•••• 4567", sent.maskedPhoneNumber)
        assertEquals("verif-id-1", sent.verificationId)
        assertTrue(sent.hasResendToken)

        // Immediate resend blocked by 60s cooldown
        val tooSoon = manager.sendVerificationCode(
            "+15551234567",
            activity,
            isResend = true,
            nowMs = now + 10_000L
        )
        assertTrue(tooSoon.isFailure)
        assertEquals(1, fakeGateway.startCalls)
        assertTrue(tooSoon.exceptionOrNull()?.message?.contains("wait", ignoreCase = true) == true)

        // Resend allowed after cooldown elapses
        val resendOk = manager.sendVerificationCode(
            "+15551234567",
            activity,
            isResend = true,
            nowMs = now + PhoneAuthManager.RESEND_COOLDOWN_MS + 1L
        )
        assertTrue(resendOk.isSuccess)
        assertEquals(2, fakeGateway.startCalls)
        assertTrue(fakeGateway.lastIsResend)
    }

    @Test
    fun sendVerificationCode_mapsConsoleAndFingerprintErrorsAndAutoVerify() {
        // ERROR_OPERATION_NOT_ALLOWED -> Firebase Console guidance
        fakeGateway.onStart = { _, _, callbacks ->
            callbacks.onFailed(FirebaseAuthException("ERROR_OPERATION_NOT_ALLOWED", "Phone disabled"))
        }
        manager.sendVerificationCode("+15551234567", activity)
        val disabledErr = manager.state.value as PhoneAuthState.Error
        assertTrue(disabledErr.message.contains("Firebase Console"))
        assertTrue(disabledErr.message.contains("Phone"))

        // ERROR_APP_NOT_AUTHORIZED -> SHA-1/SHA-256 fingerprint guidance
        fakeGateway.onStart = { _, _, callbacks ->
            callbacks.onFailed(FirebaseAuthException("ERROR_APP_NOT_AUTHORIZED", "Not authorized"))
        }
        manager.sendVerificationCode("+15551234567", activity)
        val appAuthErr = manager.state.value as PhoneAuthState.Error
        assertTrue(appAuthErr.message.contains("SHA-1/SHA-256"))

        // Instant verification / SMS auto-retrieval completes directly
        fakeGateway.onStart = { _, _, callbacks ->
            callbacks.onAutoVerified(PhoneAuthUserSnapshot("uid-auto", "+15551234567", "Auto User"))
        }
        manager.sendVerificationCode("+15551234567", activity, mode = PhoneAuthMode.SIGN_IN)
        val verified = manager.state.value as PhoneAuthState.Verified
        assertEquals("uid-auto", verified.user.uid)
        assertEquals(PhoneAuthMode.SIGN_IN, verified.mode)
        assertEquals(1, fakeGateway.clearResendCalls)
    }

    @Test
    fun verifyCode_routesSignInLinkReauthAndHandlesExpiredSession() = runBlocking {
        // Rejects invalid OTP and missing verification ID
        val badOtp = manager.verifyCode("12")
        assertTrue(badOtp.isFailure)
        val noVerifId = manager.verifyCode("123456")
        assertTrue(noVerifId.isFailure)

        // SIGN_IN
        fakeGateway.onStart = { _, _, callbacks ->
            callbacks.onCodeSent("v-signin", hasResendToken = true)
        }
        manager.sendVerificationCode("+15551234567", activity, mode = PhoneAuthMode.SIGN_IN)
        val signIn = manager.verifyCode("123456")
        assertTrue(signIn.isSuccess)
        assertEquals("uid-phone-signin", signIn.getOrThrow().uid)
        assertEquals(1, fakeGateway.signInCalls)

        // LINK_ACCOUNT
        manager.sendVerificationCode("+15551234567", activity, mode = PhoneAuthMode.LINK_ACCOUNT)
        val linked = manager.verifyCode("654321")
        assertTrue(linked.isSuccess)
        assertEquals("uid-phone-link", linked.getOrThrow().uid)
        assertEquals(1, fakeGateway.linkCalls)

        // REAUTHENTICATE
        manager.sendVerificationCode("+15551234567", activity, mode = PhoneAuthMode.REAUTHENTICATE)
        val reauth = manager.verifyCode("111222")
        assertTrue(reauth.isSuccess)
        assertEquals("uid-phone-reauth", reauth.getOrThrow().uid)
        assertEquals(1, fakeGateway.reauthCalls)

        // ERROR_SESSION_EXPIRED disables retrying the stale code
        fakeGateway.signInResult = Result.failure(
            FirebaseAuthException("ERROR_SESSION_EXPIRED", "Expired")
        )
        manager.sendVerificationCode("+15551234567", activity, mode = PhoneAuthMode.SIGN_IN)
        val expired = manager.verifyCode("999999")
        assertTrue(expired.isFailure)
        val errState = manager.state.value as PhoneAuthState.Error
        assertFalse(errState.canRetryCode)
        assertTrue(errState.message.contains("expired", ignoreCase = true))
    }

    @Test
    fun phoneAuthDialog_numberStepShowsModesWhenSignedInAndSends() {
        var sentPhone: String? = null
        var sentMode: PhoneAuthMode? = null
        var sentResend: Boolean? = null

        composeRule.setContent {
            EchoTalkTheme {
                PhoneAuthDialog(
                    state = PhoneAuthState.Idle,
                    isSignedInForLinkOrReauth = true,
                    initialMode = PhoneAuthMode.SIGN_IN,
                    onSendCode = { phone, mode, isResend ->
                        sentPhone = phone
                        sentMode = mode
                        sentResend = isResend
                    },
                    onVerifyCode = { _, _, _ -> },
                    onChangeNumber = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("phone_auth_number_input").assertIsDisplayed()
        composeRule.onNodeWithTag("phone_auth_mode_sign_in").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("phone_auth_mode_link").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("phone_auth_mode_reauth").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("phone_auth_send_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Protected by Play Integrity / reCAPTCHA. Numbers and codes are never logged.")
            .assertIsDisplayed()

        composeRule.onNodeWithTag("phone_auth_number_input").performTextInput("+15551234567")
        composeRule.onNodeWithTag("phone_auth_mode_reauth").performClick()
        composeRule.onNodeWithTag("phone_auth_send_button").performClick()

        assertEquals("+15551234567", sentPhone)
        assertEquals(PhoneAuthMode.REAUTHENTICATE, sentMode)
        assertEquals(false, sentResend)
    }

    @Test
    fun phoneAuthDialog_codeStepMasksPhoneEnforcesTargetsAndVerifiesCode() {
        var verifiedCode: String? = null
        var verifiedId: String? = null
        var verifiedMode: PhoneAuthMode? = null
        var changedNumber = false

        composeRule.setContent {
            EchoTalkTheme {
                PhoneAuthDialog(
                    state = PhoneAuthState.CodeSent(
                        phoneNumber = "+15551234567",
                        maskedPhoneNumber = "•••• 4567",
                        verificationId = "verif-abc",
                        resendAvailableAtMs = System.currentTimeMillis() + 45_000L,
                        hasResendToken = true,
                        mode = PhoneAuthMode.LINK_ACCOUNT,
                        isSignedInForLinkOrReauth = true
                    ),
                    isSignedInForLinkOrReauth = true,
                    initialMode = PhoneAuthMode.LINK_ACCOUNT,
                    onSendCode = { _, _, _ -> },
                    onVerifyCode = { code, vid, mode ->
                        verifiedCode = code
                        verifiedId = vid
                        verifiedMode = mode
                    },
                    onChangeNumber = { changedNumber = true },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Enter the SMS verification code sent to •••• 4567.").assertIsDisplayed()
        composeRule.onNodeWithTag("phone_auth_code_input").assertIsDisplayed()
        composeRule.onNodeWithTag("phone_auth_verify_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("phone_auth_change_number_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("phone_auth_resend_button")
            .assertHeightIsAtLeast(48.dp)
            .assertIsNotEnabled()

        composeRule.onNodeWithTag("phone_auth_code_input").performTextInput("654321")
        composeRule.onNodeWithTag("phone_auth_verify_button").performClick()

        assertEquals("654321", verifiedCode)
        assertEquals("verif-abc", verifiedId)
        assertEquals(PhoneAuthMode.LINK_ACCOUNT, verifiedMode)

        composeRule.onNodeWithTag("phone_auth_change_number_button").performClick()
        assertTrue(changedNumber)
    }

    @Test
    fun phoneAuthDialog_hidesModeChipsWhenSignedOut() {
        composeRule.setContent {
            EchoTalkTheme {
                PhoneAuthDialog(
                    state = PhoneAuthState.Idle,
                    isSignedInForLinkOrReauth = false,
                    onSendCode = { _, _, _ -> },
                    onVerifyCode = { _, _, _ -> },
                    onChangeNumber = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("phone_auth_mode_link").assertDoesNotExist()
        composeRule.onNodeWithTag("phone_auth_mode_reauth").assertDoesNotExist()
    }

    private class FakePhoneAuthGateway : PhoneAuthGateway {
        var signedIn = false
        var startCalls = 0
        var signInCalls = 0
        var linkCalls = 0
        var reauthCalls = 0
        var clearResendCalls = 0
        var lastPhoneNumber: String? = null
        var lastIsResend = false
        var onStart: ((String, Boolean, PhoneVerificationCallbacks) -> Unit)? = null
        var signInResult: Result<PhoneAuthUserSnapshot> =
            Result.success(PhoneAuthUserSnapshot("uid-phone-signin", "+15551234567", null))

        override fun hasCurrentUser(): Boolean = signedIn

        override fun startVerification(
            phoneNumber: String,
            activity: Activity,
            timeoutSeconds: Long,
            isResend: Boolean,
            mode: PhoneAuthMode,
            callbacks: PhoneVerificationCallbacks
        ) {
            startCalls++
            lastPhoneNumber = phoneNumber
            lastIsResend = isResend
            onStart?.invoke(phoneNumber, isResend, callbacks)
        }

        override suspend fun signInWithCode(
            verificationId: String,
            smsCode: String
        ): Result<PhoneAuthUserSnapshot> {
            signInCalls++
            return signInResult
        }

        override suspend fun linkWithCode(
            verificationId: String,
            smsCode: String
        ): Result<PhoneAuthUserSnapshot> {
            linkCalls++
            return Result.success(PhoneAuthUserSnapshot("uid-phone-link", "+15551234567", null))
        }

        override suspend fun reauthenticateWithCode(
            verificationId: String,
            smsCode: String
        ): Result<PhoneAuthUserSnapshot> {
            reauthCalls++
            return Result.success(PhoneAuthUserSnapshot("uid-phone-reauth", "+15551234567", null))
        }

        override fun clearResendToken() {
            clearResendCalls++
        }
    }
}
