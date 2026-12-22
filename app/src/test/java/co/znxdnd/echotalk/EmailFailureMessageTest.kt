package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.auth.AuthConstants
import co.znxdnd.echotalk.auth.EmailDeliveryErrorClassifier
import co.znxdnd.echotalk.data.remote.SupabaseAuthService
import co.znxdnd.echotalk.ui.screens.EmailCodeResendTimer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EmailFailureMessageTest {

    private val testDispatcher = RobolectricTestCleanup.createTestDispatcher()
    private lateinit var context: Context

    @Before
    fun setUp() {
        RobolectricTestCleanup.setUpDeterministicTest(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        RobolectricTestCleanup.tearDownDeterministicTest(testDispatcher)
    }

    @Test
    fun emailDeliveryClassifier_identifiesSmtpAndServerDeliveryFailures() {
        assertTrue(EmailDeliveryErrorClassifier.isEmailDeliveryFailure("Error sending confirmation email", 500))
        assertTrue(EmailDeliveryErrorClassifier.isEmailDeliveryFailure("unexpected_failure: smtp connection refused", 504))
        assertTrue(EmailDeliveryErrorClassifier.isEmailDeliveryFailure("Internal server error", 502))
        assertFalse(EmailDeliveryErrorClassifier.isEmailDeliveryFailure("Invalid login credentials", 400))
    }

    @Test
    fun parseEdgeFunctionFailure_mapsSmtpErrorToFriendlyMessage() {
        val service = SupabaseAuthService.getInstance(context)
        val ex = service.parseEdgeFunctionFailure(
            statusCode = 500,
            bodyText = """{"error":"Error sending recovery email via SMTP"}"""
        )
        assertEquals(AuthConstants.EMAIL_DELIVERY_ERROR_MESSAGE, ex.message)
    }

    @Test
    fun retryCooldown_isSixtySecondsAndEnforcesDisabledStateUntilZero() {
        assertEquals(60, AuthConstants.EMAIL_RETRY_COOLDOWN_SECONDS)
        assertEquals(60, EmailCodeResendTimer.COOLDOWN_SECONDS)
        assertFalse(EmailCodeResendTimer.isResendEnabled(secondsRemaining = 45, isBusy = false))
        assertTrue(EmailCodeResendTimer.isResendEnabled(secondsRemaining = 0, isBusy = false))
        assertEquals(59, EmailCodeResendTimer.tickDown(60))
        assertEquals("Resend in 45s", EmailCodeResendTimer.formatResendLabel(45))
    }
}
