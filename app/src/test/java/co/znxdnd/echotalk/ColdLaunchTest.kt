package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.auth.AuthManager
import co.znxdnd.echotalk.auth.LastSignedInEmailStore
import co.znxdnd.echotalk.auth.SessionOwnerStore
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import org.junit.After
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
class ColdLaunchTest {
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
    fun coldLaunchStartsCleanlyWithoutSyntheticOrPlaceholderSession() {
        val mgr = AuthManager.getInstance(context)
        assertNull(mgr.currentUser.value)
        assertFalse(mgr.isDegradedReconnecting.value)
        assertTrue(mgr.isSyntheticOrPlaceholderUid("fb_abc"))
        assertTrue(mgr.isSyntheticOrPlaceholderUid("u-zavier"))
        assertFalse(mgr.isSyntheticOrPlaceholderUid("11111111-2222-3333-4444-555555555555"))
        // Exposes memory session fallback flag cleanly
        val fallbackFlag = SupabaseClientProvider.isUsingInMemorySessionFallback
        assertFalse("Default cold launch prior to client init should not report memory fallback", fallbackFlag)
    }
}
