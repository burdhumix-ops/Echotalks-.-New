package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.motion.EchoMotion
import org.junit.Assert.assertEquals
import org.junit.Test

class BubbleSpringTest {

    @Test
    fun bubbleSpringUsesSmoothPart3Parameters() {
        val spec = EchoMotion.bubbleSpring<Float>()
        assertEquals(0.8f, spec.dampingRatio, 0.001f)
        assertEquals(380f, spec.stiffness, 0.001f)
    }
}
