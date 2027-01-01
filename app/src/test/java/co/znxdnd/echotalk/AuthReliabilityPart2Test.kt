package co.znxdnd.echotalk

import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import co.znxdnd.echotalk.auth.GoogleAuthManager
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthReliabilityPart2Test {

    @Test
    fun googleAuthErrorMapping_handlesInterruptedUnsupportedAndDeveloperError() {
        val cancelled = GoogleAuthManager.mapGoogleAuthError(GetCredentialCancellationException("cancelled"))
        assertTrue(cancelled.contains("cancelled", ignoreCase = true))

        val interrupted = GoogleAuthManager.mapGoogleAuthError(GetCredentialInterruptedException("interrupted"))
        assertTrue(interrupted.contains("interrupted", ignoreCase = true))

        val unsupported = GoogleAuthManager.mapGoogleAuthError(GetCredentialUnsupportedException("unsupported"))
        assertTrue(unsupported.contains("Play Services", ignoreCase = true))

        val providerMissing = GoogleAuthManager.mapGoogleAuthError(GetCredentialProviderConfigurationException("missing"))
        assertTrue(providerMissing.contains("Play Services", ignoreCase = true))

        val noCred = GoogleAuthManager.mapGoogleAuthError(NoCredentialException("none"))
        assertTrue(noCred.contains("No Google account", ignoreCase = true))

        val devErr = GoogleAuthManager.mapGoogleAuthError(RuntimeException("DEVELOPER_ERROR [10] 28444"))
        assertTrue(devErr.contains("SHA-1", ignoreCase = true))
    }
}
