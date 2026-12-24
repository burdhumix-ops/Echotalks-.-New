package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.motion.sharedAvatarKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class SharedElementTest {

    @Test
    fun sharedAvatarKeysAreStableAndUniquePerUserId() {
        assertEquals("avatar-u1", sharedAvatarKey("u1"))
        assertNotEquals(sharedAvatarKey("u1"), sharedAvatarKey("u2"))
    }
}
