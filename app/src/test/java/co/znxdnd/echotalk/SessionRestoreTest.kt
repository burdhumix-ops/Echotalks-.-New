package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.auth.AuthManager
import co.znxdnd.echotalk.auth.LastSignedInEmailStore
import co.znxdnd.echotalk.auth.SessionOwnerStore
import co.znxdnd.echotalk.data.remote.SupabaseAuthUser
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SessionRestoreTest {
    private val dispatcher = RobolectricTestCleanup.createTestDispatcher()
    private lateinit var context: Context
    private lateinit var backend: TestAuthBackendBridge

    @Before
    fun setUp() {
        RobolectricTestCleanup.setUpDeterministicTest(dispatcher)
        context = ApplicationProvider.getApplicationContext()
        backend = TestAuthBackendBridge()
        AuthManager.getInstance(context).setBackendForTesting(backend)
    }

    @After
    fun tearDown() {
        LastSignedInEmailStore.clear(context)
        SessionOwnerStore(context).clear()
        RobolectricTestCleanup.tearDownDeterministicTest(dispatcher)
    }

    @Test
    fun restoreSupabaseSessionReturnsAuthoritativeUserWhenAvailable() = runTest(dispatcher) {
        val supaUser = SupabaseAuthUser("33333333-4444-5555-6666-777777777777", "sam@example.com", "Sam")
        backend.supabaseUser = supaUser
        val restored = backend.restoreSupabaseSession()
        assertNotNull(restored)
        assertEquals(supaUser.id, restored?.id)
        assertEquals(1, backend.restoreCallCount)
    }
}
