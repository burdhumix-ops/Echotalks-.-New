package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.utils.ResilienceGuardian
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackgroundForegroundTest {
    @Test
    fun foregroundEventExecutesSelfRepairSafelyWithoutCrashing() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        ResilienceGuardian.init(context)
        val repo = co.znxdnd.echotalk.data.repository.EchoTalkRepository.getInstance()
        val queue = co.znxdnd.echotalk.data.local.OfflineQueueManager.getInstance(context)
        ResilienceGuardian.onAppForegrounded(context, repo, queue)
        val summary = ResilienceGuardian.buildDiagnosticSummary(context)
        assertTrue(summary.isNotBlank())
    }
}
