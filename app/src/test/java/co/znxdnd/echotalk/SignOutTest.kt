package co.znxdnd.echotalk

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.auth.FirebaseAuthManager
import co.znxdnd.echotalk.auth.OnboardingManager
import co.znxdnd.echotalk.auth.OnboardingState
import co.znxdnd.echotalk.auth.SessionOwnerStore
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.repository.SessionMode
import co.znxdnd.echotalk.ui.screens.SettingsScreen
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SignOutTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = RobolectricTestCleanup.createTestDispatcher()
    private lateinit var context: Context

    @Before
    fun setUp() {
        RobolectricTestCleanup.setUpDeterministicTest(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        SessionOwnerStore(context).clear()
    }

    @After
    fun tearDown() {
        SessionOwnerStore(context).clear()
        RobolectricTestCleanup.tearDownDeterministicTest(testDispatcher)
    }

    @Test
    fun performFullLogout_resetsSessionOwnerOnboardingAndUserDraftsOffline() {
        runBlocking {
            val repo = EchoTalkRepository.getInstance()
            val pm = PersonalizationManager.getInstance(context)
            val uid = "logout-user-1"
            repo.activateAuthenticatedSessionSuspend(uid, User(id = uid, name = "Signed In User"))
            SessionOwnerStore(context).setActiveOwnerUid(uid)
            pm.saveDmDraft("partner-9", "Unsent note")

            val result = FirebaseAuthManager.getInstance(context).performFullLogout(
                targetContext = context,
                clearUserLocalData = true
            )

            assertTrue(result.isSuccess)
            assertEquals(SessionMode.SIGNED_OUT, repo.sessionMode.value)
            assertEquals("", repo.currentUser.value.id)
            assertNull(repo.resolveCanonicalAccountId())
            assertNull(SessionOwnerStore(context).getActiveOwnerUid())
            assertFalse(FirebaseAuthManager.getInstance(context).isSignedIn.value)
            assertEquals("", pm.getDmDraft("partner-9"))
            assertTrue(OnboardingManager.getInstance(context).state.value is OnboardingState.AuthenticationRequired)
        }
    }

    @Test
    fun settingsScreen_opensOfflineAndSignsOutCleanlyViaVisibleControl() {
        val repo = EchoTalkRepository.getInstance()
        runBlocking {
            repo.activateAuthenticatedSessionSuspend("settings-uid-1", User(id = "settings-uid-1", name = "Settings User"))
        }
        SessionOwnerStore(context).setActiveOwnerUid("settings-uid-1")
        var dismissed = false

        composeRule.setContent {
            EchoTalkTheme {
                SettingsScreen(
                    repository = repo,
                    onDismiss = { dismissed = true },
                    onTriggerBackdoor = {},
                    onOpenVault = {}
                )
            }
        }
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)

        composeRule.onNodeWithTag("settings_main_list")
            .performScrollToNode(hasTestTag("settings_main_sign_out_button"))
        composeRule.onNodeWithTag("settings_main_sign_out_button")
            .assertIsDisplayed()
            .performClick()
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)

        composeRule.onNodeWithTag("confirm_logout_button")
            .assertIsDisplayed()
            .performClick()
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)

        assertTrue(dismissed)
        assertEquals(SessionMode.SIGNED_OUT, repo.sessionMode.value)
        assertNull(SessionOwnerStore(context).getActiveOwnerUid())
        assertTrue(OnboardingManager.getInstance(context).state.value is OnboardingState.AuthenticationRequired)
    }
}
