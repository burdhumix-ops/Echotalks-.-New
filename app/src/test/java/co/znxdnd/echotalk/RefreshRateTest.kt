package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RefreshRateTest {

    @Test
    fun mainActivityRequestsHighestRefreshRateOnResumeAndSafelyGuardsApi30() {
        val motionFile = listOf(
            File("src/main/java/co/znxdnd/echotalk/ui/motion/EchoMotion.kt"),
            File("app/src/main/java/co/znxdnd/echotalk/ui/motion/EchoMotion.kt")
        ).first { it.exists() }.readText()
        val mainActivityFile = listOf(
            File("src/main/java/co/znxdnd/echotalk/MainActivity.kt"),
            File("app/src/main/java/co/znxdnd/echotalk/MainActivity.kt")
        ).first { it.exists() }.readText()

        assertTrue(motionFile.contains("Build.VERSION.SDK_INT >= 30"))
        assertTrue(motionFile.contains("preferredDisplayModeId = best.modeId"))
        assertTrue(mainActivityFile.contains("requestHighestRefreshRate()"))
    }
}
