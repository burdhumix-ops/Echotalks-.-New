package co.znxdnd.echotalk

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.auth.AuthConstants
import co.znxdnd.echotalk.auth.FirebaseAuthManager
import co.znxdnd.echotalk.auth.PasswordRuleErrorMapper
import co.znxdnd.echotalk.auth.PasswordStrengthEvaluator
import co.znxdnd.echotalk.ui.screens.AuthScreenMode
import co.znxdnd.echotalk.ui.screens.AuthViewModel
import kotlinx.coroutines.runBlocking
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PasswordRuleTest {

    private val testDispatcher = RobolectricTestCleanup.createTestDispatcher()
    private lateinit var app: Application

    @Before
    fun setUp() {
        RobolectricTestCleanup.setUpDeterministicTest(testDispatcher)
        app = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        RobolectricTestCleanup.tearDownDeterministicTest(testDispatcher)
    }

    @Test
    fun evaluator_acceptsStrongPasswordsAndExplainsShortOnes() {
        assertEquals(8, AuthConstants.MIN_SIGNUP_PASSWORD_LENGTH)

        val tooShort = PasswordStrengthEvaluator.evaluate("Ab1!xy")
        assertFalse(tooShort.meetsMinimum)
        assertTrue(tooShort.hint.contains("8"))
        assertTrue(tooShort.hint.contains("2 more"))

        val strong = PasswordStrengthEvaluator.evaluate("MapleRiver#92")
        assertTrue(strong.meetsMinimum)
        assertEquals(4, strong.segments)
        assertEquals("Strong", strong.label)

        val eightCharStrong = PasswordStrengthEvaluator.evaluate("Echo#92z")
        assertTrue(eightCharStrong.meetsMinimum)
        assertTrue(eightCharStrong.segments >= 3)
    }

    @Test
    fun serverWeakPasswordMapper_explainsExactMissingRequirements() {
        val lenAndClasses = PasswordRuleErrorMapper.mapServerWeakPasswordError(
            "Password should be at least 8 characters. Password should contain at least one character of each: abcdefghijklmnopqrstuvwxyz, ABCDEFGHIJKLMNOPQRSTUVWXYZ, 0123456789."
        )
        assertTrue(lenAndClasses.contains("at least 8 characters"))
        assertTrue(lenAndClasses.contains("a lowercase letter"))
        assertTrue(lenAndClasses.contains("an uppercase letter"))
        assertTrue(lenAndClasses.contains("a number"))

        val symbolRequired = PasswordRuleErrorMapper.mapServerWeakPasswordError(
            "weak_password: Password requires a special symbol and at least 10 characters"
        )
        assertTrue(symbolRequired.contains("at least 10 characters"))
        assertTrue(symbolRequired.contains("a symbol"))

        val genericFallback = PasswordRuleErrorMapper.mapServerWeakPasswordError("weak_password")
        assertEquals("Password must be at least 8 characters.", genericFallback)
    }

    @Test
    fun signUpStep1_rejectsInvalidInputsClearlyAndNeverLeavesLoadingStuck() {
        runBlocking {
            val authMgr = FirebaseAuthManager.getInstance(app)
            val shortRes = authMgr.signUpAccountStep1("alex@example.com", "short")
            assertTrue(shortRes.isFailure)
            assertTrue(shortRes.exceptionOrNull()?.message.orEmpty().contains("8 characters"))
            assertFalse(authMgr.isLoading.value)

            val badEmailRes = authMgr.signUpAccountStep1("not-an-email", "StrongPass#2026")
            assertTrue(badEmailRes.isFailure)
            assertTrue(badEmailRes.exceptionOrNull()?.message.orEmpty().contains("valid email", ignoreCase = true))
            assertFalse(authMgr.isLoading.value)
        }
    }

    @Test
    fun authViewModel_advancesFromEmailOtpToStep2WithoutGettingStuck() {
        val vm = AuthViewModel(app, SavedStateHandle())
        vm.switchMode(AuthScreenMode.CREATE_ACCOUNT)
        vm.onSignUpEmailChanged("newuser@example.com")
        vm.onSignUpPasswordChanged("StrongPass#2026")

        assertNull(vm.uiState.value.signUpEmailError)
        assertNull(vm.uiState.value.signUpPasswordError)
        assertTrue(vm.uiState.value.passwordStrength.meetsMinimum)

        vm.onEmailVerificationComplete("verified-uid-42")
        assertEquals(2, vm.uiState.value.signUpStep)
        assertEquals("verified-uid-42", vm.uiState.value.signUpUid)
        assertFalse(vm.uiState.value.isLoading)
    }
}
