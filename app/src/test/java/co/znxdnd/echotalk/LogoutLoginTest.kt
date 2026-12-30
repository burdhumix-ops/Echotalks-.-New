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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LogoutLoginTest {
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
    fun signOutClearsProvidersAndAllowsCleanReLogin() = runTest(dispatcher) {
        val supaUser = SupabaseAuthUser("44444444-5555-6666-7777-888888888888", "lee@example.com", "Lee")
        backend.onFirebaseSignIn = { email, _ ->
            ProviderResult.Success(FirebaseUserRecord("fb-lee", email, "Lee", emailVerified = true, providerIds = listOf("password"))
                .also { backend.firebaseUser = it })
        }
        backend.onSupabaseSignIn = { _, _ ->
            backend.supabaseUser = supaUser
            ProviderResult.Success(supaUser)
        }

        val mgr = AuthManager.getInstance(context)
        assertTrue(mgr.signInWithIdentifier("lee@example.com", "Pass12345!").isSuccess)
        assertEquals(supaUser.id, SessionOwnerStore(context).getActiveOwnerUid())

        mgr.signOutSuspend()
        assertEquals(1, backend.fbSignOutCount)
        assertEquals(1, backend.supaSignOutCount)
        assertNull(backend.supabaseUser)
        assertNull(backend.firebaseUser)

        val secondLogin = mgr.signInWithIdentifier("lee@example.com", "Pass12345!")
        assertTrue(secondLogin.isSuccess)
        assertEquals(supaUser.id, secondLogin.getOrThrow())
    }
}
