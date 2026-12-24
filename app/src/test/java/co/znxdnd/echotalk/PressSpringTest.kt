package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.motion.EchoMotion
import org.junit.Assert.assertEquals
import org.junit.Test

class PressSpringTest {

    @Test
    fun pressSpringUsesSnappyPart3Parameters() {
        val spec = EchoMotion.pressSpring<Float>()
        assertEquals(0.6f, spec.dampingRatio, 0.001f)
        assertEquals(700f, spec.stiffness, 0.001f)
    }
}
