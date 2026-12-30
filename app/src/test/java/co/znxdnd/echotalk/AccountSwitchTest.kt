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
class AccountSwitchTest {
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
    fun switchingAccountsReplacesSessionOwnerWithNewAuthoritativeUid() = runTest(dispatcher) {
        val userA = SupabaseAuthUser("aaaa1111-1111-1111-1111-111111111111", "a@example.com", "A")
        val userB = SupabaseAuthUser("bbbb2222-2222-2222-2222-222222222222", "b@example.com", "B")
        backend.onFirebaseSignIn = { email, _ ->
            val rec = FirebaseUserRecord("fb-$email", email, "User", emailVerified = true, providerIds = listOf("password"))
            backend.firebaseUser = rec
            ProviderResult.Success(rec)
        }
        backend.onSupabaseSignIn = { email, _ ->
            val picked = if (email.startsWith("a@")) userA else userB
            backend.supabaseUser = picked
            ProviderResult.Success(picked)
        }

        val mgr = AuthManager.getInstance(context)
        assertTrue(mgr.signInWithIdentifier("a@example.com", "Pass12345!").isSuccess)
        assertEquals(userA.id, SessionOwnerStore(context).getActiveOwnerUid())

        mgr.signOutSuspend()
        assertTrue(mgr.signInWithIdentifier("b@example.com", "Pass12345!").isSuccess)
        assertEquals(userB.id, SessionOwnerStore(context).getActiveOwnerUid())
    }
}
