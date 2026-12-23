package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.storage.DriveAccountAndErrorHelper
import co.znxdnd.echotalk.data.storage.DriveManager
import com.google.android.gms.common.api.Scope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DriveAccountHintTest {

    @Test
    fun `resolveGoogleAccountHint builds google account only for google session with valid email`() {
        val hint = DriveAccountAndErrorHelper.resolveGoogleAccountHint("alex@gmail.com", isGoogleSession = true)
        assertNotNull(hint)
        assertEquals("alex@gmail.com", hint?.name)
        assertEquals("com.google", hint?.type)

        assertNull(DriveAccountAndErrorHelper.resolveGoogleAccountHint("alex@gmail.com", isGoogleSession = false))
        assertNull(DriveAccountAndErrorHelper.resolveGoogleAccountHint("not-an-email", isGoogleSession = true))
        assertNull(DriveAccountAndErrorHelper.resolveGoogleAccountHint("", isGoogleSession = true))
    }

    @Test
    fun `buildAuthorizationRequest preserves requested scope and builds with or without account hint`() {
        val withHint = DriveAccountAndErrorHelper.buildAuthorizationRequest(
            scopes = listOf(Scope(DriveManager.SCOPE_DRIVE_APPDATA)),
            accountHintEmail = "alex@gmail.com",
            isGoogleSession = true
        )
        assertNotNull(withHint)
        assertEquals("alex@gmail.com", withHint.account?.name)

        val withoutHint = DriveAccountAndErrorHelper.buildAuthorizationRequest(
            scopes = listOf(Scope(DriveManager.SCOPE_DRIVE_APPDATA)),
            accountHintEmail = null,
            isGoogleSession = false
        )
        assertNull(withoutHint.account)
    }

    @Test
    fun `accountsMismatch detects differing signed-in and drive emails case-insensitively`() {
        assertFalse(DriveAccountAndErrorHelper.accountsMismatch("Alex@Gmail.com", "alex@gmail.com"))
        assertFalse(DriveAccountAndErrorHelper.accountsMismatch(null, "alex@gmail.com"))
        assertFalse(DriveAccountAndErrorHelper.accountsMismatch("alex@gmail.com", null))
        assertTrue(DriveAccountAndErrorHelper.accountsMismatch("alex@gmail.com", "other@gmail.com"))
    }
}
