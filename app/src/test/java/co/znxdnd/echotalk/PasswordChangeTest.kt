package co.znxdnd.echotalk

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.auth.FirebaseAuthManager
import co.znxdnd.echotalk.ui.components.ChangePasswordDialog
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PasswordChangeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = RobolectricTestCleanup.createTestDispatcher()
    private lateinit var context: Context
    private lateinit var authManager: FirebaseAuthManager

    @Before
    fun setUp() {
        RobolectricTestCleanup.setUpDeterministicTest(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        authManager = FirebaseAuthManager.getInstance(context)
    }

    @After
    fun tearDown() {
        RobolectricTestCleanup.tearDownDeterministicTest(testDispatcher)
    }

    @Test
    fun validateSetPassword_enforcesEightCharPolicyAndMatchForGoogleUsers() {
        val shortErr = authManager.validateSetPassword("123456", "123456")
        assertTrue(shortErr.orEmpty().contains("8"))

        val mismatchErr = authManager.validateSetPassword("StrongPass#1", "Different#2")
        assertEquals("New passwords do not match.", mismatchErr)

        assertNull(authManager.validateSetPassword("StrongPass#1", "StrongPass#1"))
    }

    @Test
    fun setPasswordForGoogleAccount_succeedsInRobolectricSession() = runBlocking {
        authManager.simulateSignIn(userId = "google-user-42", email = "alex@gmail.com")
        val res = authManager.setPasswordForGoogleAccount("EchoPass#2026", "EchoPass#2026")
        assertTrue(res.isSuccess)
    }

    @Test
    fun changePasswordDialog_forGoogleAccount_rendersSetPasswordWithoutCurrentPasswordInput() {
        var submittedNew: String? = null
        var updated = false

        composeRule.setContent {
            EchoTalkTheme {
                ChangePasswordDialog(
                    onDismiss = {},
                    onPasswordUpdated = { updated = true },
                    isGoogleAccount = true,
                    onSubmitPasswordChange = { curr, next, _ ->
                        assertEquals("", curr)
                        submittedNew = next
                        Result.success(Unit)
                    }
                )
            }
        }
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)

        composeRule.onNodeWithText("Set a Password").assertIsDisplayed()
        composeRule.onNodeWithTag("change_password_current_input").assertDoesNotExist()
        composeRule.onNodeWithTag("change_password_new_input").performTextInput("EchoStrong#2026")
        composeRule.onNodeWithTag("change_password_confirm_input").performTextInput("EchoStrong#2026")
        composeRule.onNodeWithTag("change_password_submit_button").performClick()
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)

        assertEquals("EchoStrong#2026", submittedNew)
        assertTrue(updated)
    }
}
