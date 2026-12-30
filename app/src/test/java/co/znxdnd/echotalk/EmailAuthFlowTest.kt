package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.auth.AuthManager
import co.znxdnd.echotalk.auth.FirebaseUserRecord
import co.znxdnd.echotalk.auth.LastSignedInEmailStore
import co.znxdnd.echotalk.auth.ProviderResult
import co.znxdnd.echotalk.auth.SessionOwnerStore
import co.znxdnd.echotalk.data.remote.SupabaseAuthUser
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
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
class EmailAuthFlowTest {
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
    fun emailSignInPersistsAuthoritativeSupabaseUidAndNeverSyntheticId() = runTest(dispatcher) {
        val supaUser = SupabaseAuthUser("11111111-2222-3333-4444-555555555555", "alex@example.com", "Alex")
        backend.onFirebaseSignIn = { email, _ ->
            ProviderResult.Success(FirebaseUserRecord("fb_temp_123", email, "Alex", emailVerified = true, providerIds = listOf("password"))
                .also { backend.firebaseUser = it })
        }
        backend.onSupabaseSignIn = { _, _ ->
            backend.supabaseUser = supaUser
            ProviderResult.Success(supaUser)
        }

        val mgr = AuthManager.getInstance(context)
        val result = mgr.signInWithIdentifier("alex@example.com", "ValidPass123!")
        assertTrue(result.isSuccess)
        assertEquals(supaUser.id, result.getOrThrow())
        assertEquals(supaUser.id, SessionOwnerStore(context).getActiveOwnerUid())
        assertFalse(mgr.isSyntheticOrPlaceholderUid(SessionOwnerStore(context).getActiveOwnerUid()))
    }
}
