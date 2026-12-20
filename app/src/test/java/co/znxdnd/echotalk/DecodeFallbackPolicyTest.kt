package co.znxdnd.echotalk.data.media.compat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DecodeFallbackPolicyTest {

    @Test
    fun retriesOnceThenFailsWithPlainMessage() {
        val s0 = DecodeFallbackPolicy.reset()
        val (s1, action1) = DecodeFallbackPolicy.onDecoderError(s0)
        assertTrue(action1 is DecodeAction.Retry)
        assertTrue((action1 as DecodeAction.Retry).enableDecoderFallback)
        assertEquals(1, s1.attempt)
        assertFalse(s1.isFailed)

        val (s2, action2) = DecodeFallbackPolicy.onDecoderError(s1)
        assertTrue(action2 is DecodeAction.Fail)
        assertEquals(DecodeFallbackPolicy.PLAYBACK_ERROR_MESSAGE, (action2 as DecodeAction.Fail).userMessage)
        assertTrue(s2.isFailed)
        assertEquals(DecodeFallbackPolicy.PLAYBACK_ERROR_MESSAGE, s2.errorMessage)
    }
}
