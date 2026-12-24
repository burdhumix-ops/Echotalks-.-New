package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.ContactCardPayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ContactCardTest {
    @Test
    fun roundTripsContactCardJsonPayload() {
        val original = ContactCardPayload(name = "Mina Sato", username = "mina", userId = "u-42")
        val decoded = ContactCardPayload.fromJson(original.toJson())
        assertNotNull(decoded)
        assertEquals(original, decoded)
    }
}
