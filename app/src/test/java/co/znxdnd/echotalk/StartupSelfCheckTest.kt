package co.znxdnd.echotalk

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StartupSelfCheckTest {

    @Test
    fun resilienceGuardianRunsSilentStartupRepairAndAvoidsPiiOrDeviceModel() {
        val source = File("src/main/java/co/znxdnd/echotalk/utils/ResilienceGuardian.kt").readText()
        assertTrue(source.contains("fun runStartupSelfRepair("))
        assertTrue(source.contains("sanitizeCurrentUserInvariants()"))
        assertTrue(source.contains("recoverStuckTasks()"))
        assertTrue(source.contains("pruneStaleTempFiles("))
        assertTrue(source.contains("LocalDraftCrashBuffer.flushPendingSync"))
        assertTrue(source.contains("maxTransientRetries: Int = 3"))
        assertFalse(source.contains("android.os.Build.MODEL"))
        assertFalse(source.contains("KEY_LAST_CRASH_MSG, \"\${throwable.javaClass.simpleName}: \${throwable.message}\""))
    }
}
