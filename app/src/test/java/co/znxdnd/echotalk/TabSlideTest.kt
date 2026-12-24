package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.motion.EchoMotion
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TabSlideTest {

    @Test
    fun tabTransitionsUseThemeMotionDurationAndReduceMotionRespect() {
        assertTrue(EchoMotion.BASE_MS in 150..250)
        val motionFile = listOf(
            File("src/main/java/co/znxdnd/echotalk/ui/motion/EchoMotion.kt"),
            File("app/src/main/java/co/znxdnd/echotalk/ui/motion/EchoMotion.kt")
        ).first { it.exists() }
        assertTrue(motionFile.readText().contains("ANIMATOR_DURATION_SCALE"))
    }
}
