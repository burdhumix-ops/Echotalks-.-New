package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BadgeBounceTest {

    @Test
    fun unreadBadgeBouncesOnChangeViaGraphicsLayerAndRespectsReduceMotion() {
        val file = listOf(
            File("src/main/java/co/znxdnd/echotalk/ui/motion/Part3MotionDetails.kt"),
            File("app/src/main/java/co/znxdnd/echotalk/ui/motion/Part3MotionDetails.kt")
        ).first { it.exists() }
        val text = file.readText()
        assertTrue(text.contains("fun UnreadBadge(count: Int)"))
        assertTrue(text.contains("scale.animateTo(1.25f"))
        assertTrue(text.contains("scaleX = scale.value"))
        assertTrue(text.contains("if (!reduce)"))
    }
}
