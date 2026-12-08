package co.znxdnd.echotalk

import co.znxdnd.echotalk.calling.CallErrorMessages
import org.junit.Assert.assertEquals
import org.junit.Test

class CallErrorMessagesTest {

    @Test
    fun `call before message request is accepted gives a clear reason`() {
        assertEquals(
            "You can call after they reply to your message request.",
            CallErrorMessages.friendly("Calls are available after the other person accepts your message request")
        )
    }

    @Test
    fun `blocked users get a neutral message`() {
        assertEquals(
            "You can't call this person.",
            CallErrorMessages.friendly("Calling is blocked between these users")
        )
    }

    @Test
    fun `signed out users are asked to sign in`() {
        assertEquals(
            "Sign in to place calls.",
            CallErrorMessages.friendly("Authentication required to start a call")
        )
    }

    @Test
    fun `network problems say to check the connection`() {
        assertEquals(
            "No connection. Check your internet and try again.",
            CallErrorMessages.friendly("Unable to resolve host")
        )
    }

    @Test
    fun `missing or unknown errors give the generic message`() {
        assertEquals(CallErrorMessages.GENERIC, CallErrorMessages.friendly(null))
        assertEquals(CallErrorMessages.GENERIC, CallErrorMessages.friendly("something unexpected"))
    }
}
