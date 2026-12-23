package co.znxdnd.echotalk

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.auth.FirebaseAuthManager
import co.znxdnd.echotalk.ui.components.ChangeEmailDialog
import co.znxdnd.echotalk.ui.components.EmailChangeRules
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EmailChangeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @After
    fun tearDown() {
        FirebaseAuthManager.resetForTesting()
    }

    @Test
    fun `email validation rejects empty invalid and identical addresses`() {
        assertNotNull(EmailChangeRules.validate("", "old@example.com"))
        assertNotNull(EmailChangeRules.validate("bad-email", "old@example.com"))
        assertNotNull(EmailChangeRules.validate("OLD@example.com", "old@example.com"))
        assertNull(EmailChangeRules.validate("new@example.com", "old@example.com"))
    }

    @Test
    fun `requestEmailChange returns confirmation instruction when signed in`() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val authManager = FirebaseAuthManager.getInstance(ctx)
        authManager.simulateSignIn(userId = "u-1", email = "old@example.com")

        val res = authManager.requestEmailChange("new@example.com")
        assertTrue(res.isSuccess)
        assertEquals("Check your new email to confirm the change", res.getOrNull())
    }

    @Test
    fun `change email dialog shows confirmation text and enforces resend cooldown`() {
        var submittedEmail = ""
        composeRule.setContent {
            MaterialTheme {
                ChangeEmailDialog(
                    currentEmail = "old@example.com",
                    onDismiss = {},
                    onSubmitEmailChange = { email ->
                        submittedEmail = email
                        Result.success(EmailChangeRules.CONFIRMATION_SENT_MESSAGE)
                    }
                )
            }
        }

        composeRule.onNodeWithTag("change_email_input").performTextInput("updated@example.com")
        composeRule.onNodeWithTag("change_email_submit_button").performClick()
        composeRule.waitForIdle()

        assertEquals("updated@example.com", submittedEmail)
        composeRule.onNodeWithTag("change_email_confirmation_text").assertIsDisplayed()
        composeRule.onNodeWithText("Check your new email to confirm the change").assertIsDisplayed()
        composeRule.onNodeWithTag("change_email_resend_button").assertIsNotEnabled()
    }
}
