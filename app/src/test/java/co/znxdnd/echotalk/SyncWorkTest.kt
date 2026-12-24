package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SyncWorkTest {

    @Test
    fun periodicSyncWorkRequiresConnectedNetworkBatteryNotLowAnd30MinInterval() {
        val file = listOf(
            File("src/main/java/co/znxdnd/echotalk/worker/SyncWorker.kt"),
            File("app/src/main/java/co/znxdnd/echotalk/worker/SyncWorker.kt")
        ).first { it.exists() }.readText()

        assertTrue(file.contains("NetworkType.CONNECTED"))
        assertTrue(file.contains("setRequiresBatteryNotLow(true)"))
        assertTrue(file.contains("PeriodicWorkRequestBuilder<SyncWorker>(30, TimeUnit.MINUTES)"))
    }
}
