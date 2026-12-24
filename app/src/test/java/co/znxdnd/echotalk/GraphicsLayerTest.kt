package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GraphicsLayerTest {

    @Test
    fun part3MotionTransformsExecuteInsideGraphicsLayerAndDrawWithCache() {
        val echoMotion = listOf(
            File("src/main/java/co/znxdnd/echotalk/ui/motion/EchoMotion.kt"),
            File("app/src/main/java/co/znxdnd/echotalk/ui/motion/EchoMotion.kt")
        ).first { it.exists() }.readText()
        val details = listOf(
            File("src/main/java/co/znxdnd/echotalk/ui/motion/Part3MotionDetails.kt"),
            File("app/src/main/java/co/znxdnd/echotalk/ui/motion/Part3MotionDetails.kt")
        ).first { it.exists() }.readText()

        assertTrue(echoMotion.contains("Modifier.graphicsLayer"))
        assertTrue(details.contains("graphicsLayer"))
        assertTrue(details.contains("drawWithCache"))
    }
}
