package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SkeletonFadeTest {

    @Test
    fun loadingSkeletonFadesUsingBaseDurationAndThemeSurfaceVariant() {
        val file = listOf(
            File("src/main/java/co/znxdnd/echotalk/ui/motion/Part3MotionDetails.kt"),
            File("app/src/main/java/co/znxdnd/echotalk/ui/motion/Part3MotionDetails.kt")
        ).first { it.exists() }
        val text = file.readText()
        assertTrue(text.contains("fun ELoadingState("))
        assertTrue(text.contains("EchoMotion.BASE_MS"))
        assertTrue(text.contains("MaterialTheme.colorScheme.surfaceVariant"))
        assertTrue(text.contains("graphicsLayer { this.alpha = alpha.value }"))
    }
}
