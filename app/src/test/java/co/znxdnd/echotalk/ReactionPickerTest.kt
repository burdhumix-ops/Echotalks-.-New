package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.motion.EchoMotion
import org.junit.Assert.assertTrue
import org.junit.Test

class ReactionPickerTest {

    @Test
    fun reactionPickerSpringSpecSettlesQuicklyWithoutExcessiveBounce() {
        val spec = EchoMotion.pressSpring<Float>()
        assertTrue(spec.dampingRatio >= 0.5f)
        assertTrue(spec.stiffness >= 380f)
    }
}
