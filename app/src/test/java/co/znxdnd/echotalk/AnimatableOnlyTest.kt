package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AnimatableOnlyTest {

    @Test
    fun part3MotionHelpersUseAnimatableOrAnimateStateApisWithoutManualFrameLoops() {
        val motionFiles = listOf("EchoMotion.kt", "Part3MotionDetails.kt").map { name ->
            listOf(
                File("src/main/java/co/znxdnd/echotalk/ui/motion/$name"),
                File("app/src/main/java/co/znxdnd/echotalk/ui/motion/$name")
            ).first { it.exists() }.readText()
        }
        val combined = motionFiles.joinToString("\n")
        assertTrue(combined.contains("Animatable("))
        assertTrue(!combined.contains("Thread.sleep"))
        assertTrue(!combined.contains("Handler("))
    }
}
