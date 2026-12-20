package co.znxdnd.echotalk

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import co.znxdnd.echotalk.data.remote.EmailOtpValidator
import co.znxdnd.echotalk.ui.screens.EmailCodeHelpers
import co.znxdnd.echotalk.ui.screens.EmailCodeResendTimer
import co.znxdnd.echotalk.ui.screens.EmailCodeStep
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EmailCodeVerificationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = RobolectricTestCleanup.createTestDispatcher()

    @org.junit.Before
    fun setUp() {
        RobolectricTestCleanup.setUpDeterministicTest(testDispatcher)
    }

    @org.junit.After
    fun tearDown() {
        RobolectricTestCleanup.tearDownDeterministicTest(testDispatcher)
    }

    @Test
    fun codeValidation_rejects5Digits_accepts6Digits_andStripsSpacesAndNonDigits() {
        assertFalse(EmailOtpValidator.isValidSixDigitCode(""))
        assertFalse(EmailOtpValidator.isValidSixDigitCode("12345"))
        assertFalse(EmailCodeHelpers.isCompleteCode("12345"))
        assertEquals("Enter the 6-digit code.", EmailCodeHelpers.validateForSubmitOrBlur("12345"))

        assertTrue(EmailOtpValidator.isValidSixDigitCode("123456"))
        assertTrue(EmailCodeHelpers.isCompleteCode("123456"))
        assertNull(EmailCodeHelpers.validateForSubmitOrBlur("123456"))

        // Strips spaces and non-digits cleanly
        assertTrue(EmailOtpValidator.isValidSixDigitCode(" 12 34-56 "))
        assertEquals("123456", EmailOtpValidator.sanitizeInput(" 12a34-5678 "))
        assertEquals("123456", EmailCodeHelpers.sanitizeInput("ab12 34\n56!"))
        assertFalse(EmailOtpValidator.isValidSixDigitCode("1234567"))
    }

    @Test
    fun errorMapping_mapsExpiredInvalidNetworkAndFallbackMessages() {
        assertEquals(
            "That code has expired. Request a new one.",
            EmailOtpValidator.mapVerifyErrorMessage("Token has expired or is invalid")
        )
        assertEquals(
            "That code has expired. Request a new one.",
            EmailOtpValidator.mapVerifyErrorMessage("otp_EXPIRED")
        )

        assertEquals(
            "That code isn't right. Check it and try again.",
            EmailOtpValidator.mapVerifyErrorMessage("Invalid OTP code")
        )
        assertEquals(
            "That code isn't right. Check it and try again.",
            EmailOtpValidator.mapVerifyErrorMessage("Bad token provided")
        )

        assertEquals(
            "No connection. Check your internet and try again.",
            EmailOtpValidator.mapVerifyErrorMessage("Unable to resolve host", isNetwork = false)
        )
        assertEquals(
            "No connection. Check your internet and try again.",
            EmailOtpValidator.mapVerifyErrorMessage(UnknownHostException("offline").message, isNetwork = true)
        )
        assertEquals(
            "No connection. Check your internet and try again.",
            EmailOtpValidator.mapVerifyErrorMessage(SocketTimeoutException("timeout").message, isNetwork = true)
        )

        assertEquals(
            "Couldn't verify the code. Please try again.",
            EmailOtpValidator.mapVerifyErrorMessage("Unexpected 500 server error")
        )
    }

    @Test
    fun resendCooldownHelper_countsDownFrom60AndStopsAtZero() {
        var remaining = EmailCodeResendTimer.COOLDOWN_SECONDS
        assertEquals(60, remaining)
        assertFalse(EmailCodeResendTimer.isResendEnabled(remaining, isBusy = false))
        assertEquals("Resend in 60s", EmailCodeResendTimer.formatResendLabel(remaining))

        repeat(59) {
            remaining = EmailCodeResendTimer.tickDown(remaining)
        }
        assertEquals(1, remaining)
        assertFalse(EmailCodeResendTimer.isResendEnabled(remaining, isBusy = false))
        assertEquals("Resend in 1s", EmailCodeResendTimer.formatResendLabel(remaining))

        remaining = EmailCodeResendTimer.tickDown(remaining)
        assertEquals(0, remaining)
        assertTrue(EmailCodeResendTimer.isResendEnabled(remaining, isBusy = false))
        assertFalse(EmailCodeResendTimer.isResendEnabled(remaining, isBusy = true))
        assertEquals("Resend code", EmailCodeResendTimer.formatResendLabel(remaining))

        // Never dips below zero
        assertEquals(0, EmailCodeResendTimer.tickDown(0))
    }

    @Test
    fun emailCodeStep_verifyDisabledUntil6Digits_andKeepsDigitsOnError() {
        var submittedCode: String? = null
        var submitCount = 0
        var errorText by mutableStateOf<String?>(null)
        var verifying by mutableStateOf(false)

        composeRule.setContent {
            EchoTalkTheme {
                EmailCodeStep(
                    email = "alex@example.com",
                    isVerifying = verifying,
                    externalError = errorText,
                    onClearExternalError = { errorText = null },
                    onVerifyCode = {
                        submittedCode = it
                        submitCount += 1
                    },
                    onResendCode = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Check your email").assertIsDisplayed()
        composeRule.onNodeWithText("We sent a 6-digit code to alex@example.com.").assertIsDisplayed()

        // Disabled when 0 or 5 digits
        composeRule.onNodeWithTag("email_code_verify_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("email_code_input").performTextInput("12a345")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("email_code_verify_button").assertIsNotEnabled()

        // 6th digit enables Verify
        composeRule.onNodeWithTag("email_code_input").performTextInput("6")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("email_code_verify_button").assertIsEnabled()

        composeRule.onNodeWithTag("email_code_verify_button").performClick()
        composeRule.waitForIdle()
        assertEquals("123456", submittedCode)
        assertEquals(1, submitCount)

        // Setting verifying=true shows spinner and prevents double-taps
        verifying = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("email_code_verify_spinner").assertIsDisplayed()
        composeRule.onNodeWithTag("email_code_verify_button").assertIsNotEnabled()

        // Returning an error keeps all 6 typed digits intact
        verifying = false
        errorText = "That code isn't right. Check it and try again."
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("email_code_error").assertIsDisplayed()
        composeRule.onNodeWithText("That code isn't right. Check it and try again.").assertIsDisplayed()
        composeRule.onNodeWithTag("email_code_input").assertTextContains("123456")
    }

    @Test
    fun emailCodeStep_resendCountdownAndBackCallbackWorkCleanly() {
        var resendCount = 0
        var backTapped = false
        var resendNonce by mutableIntStateOf(0)

        composeRule.setContent {
            EchoTalkTheme {
                EmailCodeStep(
                    email = "sam@example.com",
                    isVerifying = false,
                    initialCooldownSeconds = 2,
                    resendSuccessNonce = resendNonce,
                    onVerifyCode = {},
                    onResendCode = {
                        resendCount += 1
                        resendNonce += 1
                    },
                    onBack = { backTapped = true }
                )
            }
        }
        composeRule.waitForIdle()

        // Disabled while counting down
        composeRule.onNodeWithTag("email_code_resend_button").assertIsNotEnabled()
        composeRule.onNodeWithText("Resend in 2s").assertIsDisplayed()

        composeRule.mainClock.advanceTimeBy(1100L)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Resend in 1s").assertIsDisplayed()

        composeRule.mainClock.advanceTimeBy(1100L)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Resend code").assertIsDisplayed()
        composeRule.onNodeWithTag("email_code_resend_button").assertIsEnabled()

        // Tapping Resend invokes callback and restarts 60s timer via resendSuccessNonce
        composeRule.onNodeWithTag("email_code_resend_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, resendCount)
        composeRule.onNodeWithText("Resend in 60s").assertIsDisplayed()
        composeRule.onNodeWithTag("email_code_resend_button").assertIsNotEnabled()

        // Tapping "Use a different email" calls onBack
        composeRule.onNodeWithTag("email_code_change_email_button").performClick()
        composeRule.waitForIdle()
        assertTrue(backTapped)
    }

    @Test
    fun authScreen_emailCodeStep_backPreservesTypedEmail() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val authManager = co.znxdnd.echotalk.auth.FirebaseAuthManager.getInstance(context)
        authManager.clearPendingEmailVerification()

        composeRule.setContent {
            EchoTalkTheme {
                co.znxdnd.echotalk.ui.screens.AuthScreen(onAuthSuccess = {})
            }
        }
        composeRule.waitForIdle()

        // Navigate to Create Account Step 1 and enter an email
        composeRule.onNodeWithTag("auth_create_account_link").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("signup_email_input").performScrollTo().performTextInput("preserve.me@example.com")
        composeRule.waitForIdle()

        // Simulate signUpWithEmail returning "code required"
        authManager.setPendingEmailVerificationForTesting("preserve.me@example.com")
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Check your email").assertIsDisplayed()
        composeRule.onNodeWithText("We sent a 6-digit code to preserve.me@example.com.").assertIsDisplayed()

        // Tapping "Use a different email" returns to Step 1 with email preserved
        composeRule.onNodeWithTag("email_code_change_email_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("signup_email_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("preserve.me@example.com").assertIsDisplayed()
    }
}
