package co.znxdnd.echotalk

import co.znxdnd.echotalk.companion.identity.CompanionIdentity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class CompanionNameTest {
    @Test
    fun displayNameIsAidenAndFullNameIsControlled() {
        assertEquals("Aiden", CompanionIdentity.DISPLAY_NAME)
        assertEquals("Nurmi Aiden", CompanionIdentity.FULL_NAME)
        assertFalse(CompanionIdentity.DISPLAY_NAME.contains("Nurmi"))
    }
}
