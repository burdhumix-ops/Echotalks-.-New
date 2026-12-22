package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.security.AppLockManager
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
class AppLockPolicyTest {

    private val testDispatcher = RobolectricTestCleanup.createTestDispatcher()
    private lateinit var context: Context
    private lateinit var appLockManager: AppLockManager

    @Before
    fun setUp() {
        RobolectricTestCleanup.setUpDeterministicTest(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        appLockManager = AppLockManager.getInstance(context)
        appLockManager.resetForTesting()
    }

    @After
    fun tearDown() {
        appLockManager.resetForTesting()
        RobolectricTestCleanup.tearDownDeterministicTest(testDispatcher)
    }

    @Test
    fun appLock_isDisabledByDefaultWithSixtySecondGracePeriod() {
        assertFalse(appLockManager.isPinEnabled.value)
        assertFalse(appLockManager.isBiometricEnabled.value)
        assertFalse(appLockManager.isAppLockEnabled())
        assertFalse(appLockManager.isLocked.value)
        assertEquals(60_000L, AppLockManager.BACKGROUND_GRACE_MS)
    }

    @Test
    fun appLock_backgroundTimerLocksOnlyAfterFullSixtySecondsAndBiometricUnlocks() {
        appLockManager.setBiometricEnabled(true)
        appLockManager.setLockOnBackground(true)
        assertTrue(appLockManager.isAppLockEnabled())

        appLockManager.onAppBackgrounded(nowMs = 10_000L)
        appLockManager.onAppForegrounded(nowMs = 69_000L) // 59s elapsed
        assertFalse(appLockManager.isLocked.value)

        appLockManager.onAppBackgrounded(nowMs = 100_000L)
        appLockManager.onAppForegrounded(nowMs = 160_000L) // 60s elapsed
        assertTrue(appLockManager.isLocked.value)

        assertTrue(appLockManager.unlockWithBiometricResult(true))
        assertFalse(appLockManager.isLocked.value)
    }
}
