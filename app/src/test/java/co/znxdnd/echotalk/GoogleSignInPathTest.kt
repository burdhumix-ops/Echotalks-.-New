package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.auth.AuthConstants
import co.znxdnd.echotalk.data.remote.SupabaseAuthService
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
class GoogleSignInPathTest {

    private val testDispatcher = RobolectricTestCleanup.createTestDispatcher()
    private lateinit var context: Context

    @Before
    fun setUp() {
        RobolectricTestCleanup.setUpDeterministicTest(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        RobolectricTestCleanup.tearDownDeterministicTest(testDispatcher)
    }

    @Test
    fun missingGoogleClientIdError_mapsToClearSetupMessage() {
        assertEquals(
            "Google sign-in isn't set up in this build",
            AuthConstants.GOOGLE_NOT_CONFIGURED_MESSAGE
        )
    }

    @Test
    fun googleTokenAudienceAndProviderErrors_mapClearly() {
        val service = SupabaseAuthService.getInstance(context)

        val audienceErr = service.mapAuthThrowable(IllegalStateException("Unacceptable audience in id_token"))
        assertTrue(audienceErr.message.orEmpty().contains("Google Sign-In client ID", ignoreCase = true))

        val providerErr = service.mapAuthThrowable(IllegalStateException("Unsupported provider: provider is not enabled"))
        assertTrue(providerErr.message.orEmpty().contains("Google Sign-In is not enabled", ignoreCase = true))

        val nonceErr = service.mapAuthThrowable(IllegalStateException("nonces mismatch"))
        assertTrue(nonceErr.message.orEmpty().contains("mismatch", ignoreCase = true))
    }
}
