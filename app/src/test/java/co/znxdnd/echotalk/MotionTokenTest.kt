package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.motion.EchoMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionTokenTest {

    @Test
    fun motionTokensMatchPart3TimingAndEasingCurves() {
        assertEquals(120, EchoMotion.FAST_MS)
        assertEquals(200, EchoMotion.BASE_MS)
        assertEquals(300, EchoMotion.SLOW_MS)
        assertTrue(EchoMotion.FAST_MS < EchoMotion.BASE_MS)
        assertTrue(EchoMotion.BASE_MS < EchoMotion.SLOW_MS)
        assertEquals(0f, EchoMotion.Standard.transform(0f), 0.001f)
        assertEquals(1f, EchoMotion.Standard.transform(1f), 0.001f)
        assertEquals(0f, EchoMotion.Decelerate.transform(0f), 0.001f)
        assertEquals(1f, EchoMotion.Decelerate.transform(1f), 0.001f)
    }
}
