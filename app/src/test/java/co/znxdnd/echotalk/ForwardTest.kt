package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.buildForwardPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ForwardTest {
    @Test
    fun sendsCommentBeforeForwardedMessageWithAttribution() {
        val steps = buildForwardPlan(comment = "Check this out", originalText = "Big news", forwardedFrom = "Mina")
        assertEquals(2, steps.size)
        assertFalse(steps[0].isForwarded)
        assertEquals("Check this out", steps[0].text)
        assertTrue(steps[1].isForwarded)
        assertEquals("Mina", steps[1].forwardedFrom)
        assertEquals("Big news", steps[1].text)
    }
}
