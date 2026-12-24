package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ImageRevealTest {

    @Test
    fun revealImageUsesBlurOnApi31PlusAndAlphaFallbackBelow() {
        val file = listOf(
            File("src/main/java/co/znxdnd/echotalk/ui/motion/Part3MotionDetails.kt"),
            File("app/src/main/java/co/znxdnd/echotalk/ui/motion/Part3MotionDetails.kt")
        ).first { it.exists() }
        val text = file.readText()
        assertTrue(text.contains("fun RevealImage("))
        assertTrue(text.contains("Build.VERSION.SDK_INT >= 31 && !reduce"))
        assertTrue(text.contains("Modifier.blur(blur)"))
        assertTrue(text.contains("Modifier.graphicsLayer { alpha ="))
    }
}
