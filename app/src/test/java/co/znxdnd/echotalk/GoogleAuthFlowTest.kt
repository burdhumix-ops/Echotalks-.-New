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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GoogleAuthFlowTest {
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
    fun googleTokenExchangePrefersAuthoritativeSupabaseIdentity() = runTest(dispatcher) {
        val supaUser = SupabaseAuthUser("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee", "maya@example.com", "Maya")
        backend.onFirebaseGoogle = {
            ProviderResult.Success(
                FirebaseUserRecord("fb_google_99", "maya@example.com", "Maya", emailVerified = true, providerIds = listOf("google.com"))
                    .also { backend.firebaseUser = it }
            )
        }
        backend.onSupabaseGoogle = { _, _, _, _ ->
            backend.supabaseUser = supaUser
            backend.supabaseGoogleSession = true
            ProviderResult.Success(supaUser)
        }

        val outcome = AuthManager.getInstance(context).exchangeGoogleIdTokenWithBothProviders(
            idToken = "id-token-test",
            fallbackEmail = "maya@example.com",
            fallbackName = "Maya",
            rawNonce = "nonce-1"
        )
        assertTrue(outcome.isSuccess)
        assertEquals("id-token-test", outcome.getOrThrow())
        assertEquals(supaUser.id, AuthManager.getInstance(context).resolveActiveUserId())
        assertEquals(supaUser.id, SessionOwnerStore(context).getActiveOwnerUid())
    }
}
