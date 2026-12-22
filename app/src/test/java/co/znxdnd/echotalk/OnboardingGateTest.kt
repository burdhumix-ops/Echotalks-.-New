package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.auth.OnboardingManager
import co.znxdnd.echotalk.auth.OnboardingState
import co.znxdnd.echotalk.auth.OnboardingStep
import co.znxdnd.echotalk.auth.SessionOwnerStore
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OnboardingGateTest {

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
    fun isNewAccountForOnboarding_enforcesTenMinuteWindowAndCompletionFlag() {
        val now = 1_750_000_000_000L
        assertTrue(OnboardingManager.isNewAccountForOnboarding(now - 30_000L, onboardingCompleted = false, nowMillis = now))
        assertTrue(OnboardingManager.isNewAccountForOnboarding(now - OnboardingManager.NEW_ACCOUNT_ONBOARDING_WINDOW_MS, onboardingCompleted = false, nowMillis = now))
        assertTrue(OnboardingManager.isNewAccountForOnboarding(now + 15_000L, onboardingCompleted = false, nowMillis = now))

        assertFalse(OnboardingManager.isNewAccountForOnboarding(now - 30_000L, onboardingCompleted = true, nowMillis = now))
        assertFalse(OnboardingManager.isNewAccountForOnboarding(now - OnboardingManager.NEW_ACCOUNT_ONBOARDING_WINDOW_MS - 1L, onboardingCompleted = false, nowMillis = now))
        assertFalse(OnboardingManager.isNewAccountForOnboarding(null, onboardingCompleted = false, nowMillis = now))
        assertFalse(OnboardingManager.isNewAccountForOnboarding(0L, onboardingCompleted = false, nowMillis = now))
    }

    @Test
    fun evaluateOnboarding_returningAccountSkipsOnboardingEvenWhenLocalPrefsCleared() {
        val returningUid = "returning-user-99"
        val oldCreatedAt = System.currentTimeMillis() - (24L * 60L * 60L * 1000L)
        val repo = EchoTalkRepository.getInstance()
        repo.setServerVerifiedUserForTesting(
            User(
                id = returningUid,
                name = "Returning Member",
                createdAt = oldCreatedAt,
                onboardingCompleted = false,
                profileCompleted = true
            )
        )

        val manager = OnboardingManager.getInstance(context)
        manager.evaluateOnboarding(returningUid)
        testDispatcher.scheduler.advanceUntilIdle()
        val deadline = System.currentTimeMillis() + 3_000L
        while (manager.state.value is OnboardingState.CheckingAccount && System.currentTimeMillis() < deadline) {
            Thread.sleep(20L)
            testDispatcher.scheduler.advanceUntilIdle()
        }

        assertEquals(OnboardingState.Completed(returningUid), manager.state.value)
        assertTrue(manager.isLocalOnboardingCompleted(returningUid))
    }

    @Test
    fun evaluateOnboarding_newAccountEntersProfileSetupWhenIncomplete() {
        val newUid = "brand-new-user-1"
        val recentCreatedAt = System.currentTimeMillis() - 60_000L
        val repo = EchoTalkRepository.getInstance()
        repo.setServerVerifiedUserForTesting(
            User(
                id = newUid,
                name = "Fresh Member",
                createdAt = recentCreatedAt,
                onboardingCompleted = false,
                profileCompleted = false
            )
        )

        val manager = OnboardingManager.getInstance(context)
        manager.evaluateOnboarding(newUid)
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(OnboardingState.ProfileSetup(newUid), manager.state.value)
        assertFalse(manager.isLocalOnboardingCompleted(newUid))
    }

    @Test
    fun evaluateOnboarding_replayStillAllowsExplicitSettingsGuideTrigger() {
        val uid = "replay-user-1"
        val manager = OnboardingManager.getInstance(context)
        manager.setLocalOnboardingCompleted(uid, true)
        manager.replayOnboarding(uid)

        assertEquals(OnboardingState.Guide(OnboardingStep.WELCOME, uid), manager.state.value)
    }

    @Test
    fun openProfilePreferencesSetup_transitionsToProfileSetupWithoutClearingGuideDone() {
        val uid = "returning-pref-user"
        val manager = OnboardingManager.getInstance(context)
        manager.setLocalProfileCompleted(uid, true)
        manager.setLocalGuideCompleted(uid, true)

        manager.openProfilePreferencesSetup(uid)

        assertEquals(OnboardingState.ProfileSetup(uid), manager.state.value)
        assertTrue(manager.isLocalOnboardingCompleted(uid))
    }
}
