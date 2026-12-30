package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.auth.AuthManager
import co.znxdnd.echotalk.auth.FirebaseUserRecord
import co.znxdnd.echotalk.auth.LastSignedInEmailStore
import co.znxdnd.echotalk.auth.ProviderFailureKind
import co.znxdnd.echotalk.auth.ProviderResult
import co.znxdnd.echotalk.auth.SessionOwnerStore
import co.znxdnd.echotalk.data.remote.SupabaseAuthUser
import java.io.IOException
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
class NetworkReconnectTest {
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
    fun degradedSessionClearsAndSyncsOnceSupabaseRecovers() = runTest(dispatcher) {
        val supaUser = SupabaseAuthUser("66666666-7777-8888-9999-aaaaaaaaaaaa", "net@example.com", "Net")
        var supabaseUp = false
        backend.onFirebaseSignIn = { email, _ ->
            val rec = FirebaseUserRecord("fb_net", email, "Net", emailVerified = true, providerIds = listOf("password"))
            backend.firebaseUser = rec
            ProviderResult.Success(rec)
        }
        backend.onSupabaseSignIn = { _, _ ->
            if (supabaseUp) {
                backend.supabaseUser = supaUser
                ProviderResult.Success(supaUser)
            } else {
                ProviderResult.Failure(ProviderFailureKind.UNREACHABLE, "offline", IOException("Offline"))
            }
        }

        val mgr = AuthManager.getInstance(context)
        assertTrue(mgr.signInWithIdentifier("net@example.com", "Pass12345!").isSuccess)
        assertTrue(mgr.isDegradedReconnecting.value)

        supabaseUp = true
        val recovered = mgr.retrySupabaseSyncFromMemory()
        assertTrue(recovered)
        assertFalse(mgr.isDegradedReconnecting.value)
        assertEquals(supaUser.id, SessionOwnerStore(context).getActiveOwnerUid())
    }
}
