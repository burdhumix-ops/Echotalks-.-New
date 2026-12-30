package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.auth.AuthManager
import co.znxdnd.echotalk.auth.LastSignedInEmailStore
import co.znxdnd.echotalk.auth.OnboardingManager
import co.znxdnd.echotalk.auth.OnboardingState
import co.znxdnd.echotalk.auth.SessionOwnerStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ForceStopRestoreTest {
    private val dispatcher = RobolectricTestCleanup.createTestDispatcher()
    private lateinit var context: Context

    @Before
    fun setUp() {
        RobolectricTestCleanup.setUpDeterministicTest(dispatcher)
        context = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        LastSignedInEmailStore.clear(context)
        SessionOwnerStore(context).clear()
        RobolectricTestCleanup.tearDownDeterministicTest(dispatcher)
    }

    @Test
    fun storedOwnerPersistsAcrossManagerResetWhileSyntheticIdsRequireAuth() {
        val realUid = "22222222-3333-4444-5555-666666666666"
        SessionOwnerStore(context).setActiveOwnerUid(realUid)
        AuthManager.resetForTesting()
        assertEquals(realUid, SessionOwnerStore(context).getActiveOwnerUid())

        val onboarding = OnboardingManager.getInstance(context)
        onboarding.evaluateOnboarding(userId = "fb_synthetic_user")
        assertTrue(
            "Synthetic fb_ UID must route to AuthenticationRequired",
            onboarding.state.value is OnboardingState.AuthenticationRequired
        )

        onboarding.evaluateOnboarding(userId = "u-zavier")
        assertTrue(
            "Placeholder u-zavier UID must route to AuthenticationRequired",
            onboarding.state.value is OnboardingState.AuthenticationRequired
        )
    }
}
