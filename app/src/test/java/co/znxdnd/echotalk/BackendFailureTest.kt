package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.auth.AuthManager
import co.znxdnd.echotalk.auth.FirebaseUserRecord
import co.znxdnd.echotalk.auth.LastSignedInEmailStore
import co.znxdnd.echotalk.auth.ProviderFailureKind
import co.znxdnd.echotalk.auth.ProviderResult
import co.znxdnd.echotalk.auth.SessionOwnerStore
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackendFailureTest {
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
    fun degradedSignInDoesNotOverwriteRealOwnerWithSyntheticFirebaseId() = runTest(dispatcher) {
        val realUid = "55555555-6666-7777-8888-999999999999"
        SessionOwnerStore(context).setActiveOwnerUid(realUid)
        LastSignedInEmailStore.save(context, "dev@example.com")

        backend.onFirebaseSignIn = { email, _ ->
            val rec = FirebaseUserRecord("fb_temp_outage", email, "Dev", emailVerified = true, providerIds = listOf("password"))
            backend.firebaseUser = rec
            ProviderResult.Success(rec)
        }
        backend.onSupabaseSignIn = { _, _ ->
            ProviderResult.Failure(ProviderFailureKind.UNREACHABLE, "network_error", IOException("Offline"))
        }

        val mgr = AuthManager.getInstance(context)
        val outcome = mgr.signInWithIdentifier("dev@example.com", "Pass12345!")
        assertTrue(outcome.isSuccess)
        assertTrue(mgr.isDegradedReconnecting.value)
        assertEquals(realUid, SessionOwnerStore(context).getActiveOwnerUid())
        assertNotEquals("fb_temp_outage", SessionOwnerStore(context).getActiveOwnerUid())
    }
}
