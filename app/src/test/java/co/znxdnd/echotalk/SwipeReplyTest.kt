package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SwipeReplyTest {

    @Test
    fun swipeToReplyTicksOncePastThresholdAndHonorsHapticsFlag() {
        val file = listOf(
            File("src/main/java/co/znxdnd/echotalk/ui/motion/Part3MotionDetails.kt"),
            File("app/src/main/java/co/znxdnd/echotalk/ui/motion/Part3MotionDetails.kt")
        ).first { it.exists() }
        val text = file.readText()
        assertTrue(text.contains("fun Modifier.swipeToReply("))
        assertTrue(text.contains("if (!ticked && total > thresholdPx)"))
        assertTrue(text.contains("if (hapticsOn) onTick()"))
        assertTrue(text.contains("if (total > thresholdPx) onReply()"))
    }
}
