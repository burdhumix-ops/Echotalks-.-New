package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.AvatarVisibility
import co.znxdnd.echotalk.data.chat.CallPermission
import org.junit.Assert.assertEquals
import org.junit.Test

class PrivacyRuleWriteTest {
    @Test
    fun usesExactServerValuesForAvatarVisibilityAndCallPermissions() {
        assertEquals("everyone", AvatarVisibility.EVERYONE.storedValue)
        assertEquals("friends", AvatarVisibility.FRIENDS.storedValue)
        assertEquals("everyone", CallPermission.EVERYONE.storedValue)
        assertEquals("friends", CallPermission.FRIENDS.storedValue)
        assertEquals("nobody", CallPermission.NOBODY.storedValue)
    }
}
