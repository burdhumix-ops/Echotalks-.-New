package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SendAnimationTest {

    @Test
    fun sendRiseUsesGraphicsLayerTranslationYAndRespectsReduceMotion() {
        val file = listOf(
            File("src/main/java/co/znxdnd/echotalk/ui/motion/EchoMotion.kt"),
            File("app/src/main/java/co/znxdnd/echotalk/ui/motion/EchoMotion.kt")
        ).first { it.exists() }
        val text = file.readText()
        assertTrue(text.contains("fun SendRise("))
        assertTrue(text.contains("rememberReduceMotion()"))
        assertTrue(text.contains("translationY = rise.value"))
        assertTrue(text.contains("tween(150, easing = EchoMotion.Standard)"))
    }
}
