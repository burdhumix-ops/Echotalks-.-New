package co.znxdnd.echotalk

import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.auth.GoogleOnlyAccountStore
import co.znxdnd.echotalk.auth.GoogleSignInRules
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GoogleOnlyNoPasswordTest {

    private lateinit var context: android.content.Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        GoogleOnlyAccountStore.clearForTesting(context)
    }

    @After
    fun tearDown() {
        GoogleOnlyAccountStore.clearForTesting(context)
    }

    @Test
    fun googleOnlyIdentifierDetectionMatchesLocallyRecordedAccount() {
        assertFalse(GoogleOnlyAccountStore.isKnownGoogleOnly(context, "person@example.com"))
        GoogleOnlyAccountStore.recordGoogleEmail(context, "Person@Example.com")
        assertTrue(GoogleOnlyAccountStore.isKnownGoogleOnly(context, "person@example.com"))
        assertFalse(GoogleOnlyAccountStore.isKnownGoogleOnly(context, "other@example.com"))
        assertFalse(GoogleOnlyAccountStore.isKnownGoogleOnly(context, "@username"))
    }

    @Test
    fun emailLinkConflictMapsToFriendlyNoPasswordMessage() {
        val raw = "identity_already_exists: Google account email already registered"
        assertTrue(GoogleSignInRules.isEmailAlreadyLinkedToPasswordError(raw))
        assertEquals(
            GoogleSignInRules.GOOGLE_LINK_FAILED_MESSAGE,
            GoogleSignInRules.mapGoogleSignInFailureMessage(raw)
        )
    }

    @Test
    fun pureHelperMatchesNormalizedEmailSet() {
        val known = setOf("User@Example.com")
        assertTrue(GoogleSignInRules.isGoogleOnlyIdentifier(" user@example.com ", known))
        assertFalse(GoogleSignInRules.isGoogleOnlyIdentifier("different@example.com", known))
    }
}
