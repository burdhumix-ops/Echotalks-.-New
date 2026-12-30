package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.utils.ResilienceGuardian
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CrashRecoveryTest {
    @Test
    fun schemaCircuitBreakerAndNonFatalReportingRecoverCleanly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        ResilienceGuardian.init(context)
        ResilienceGuardian.resetSchemaCircuitBreaker()

        ResilienceGuardian.markSchemaMissing("TestSource", "Simulated missing column")
        assertTrue(ResilienceGuardian.isSchemaCircuitOpen())

        ResilienceGuardian.markSchemaHealthy()
        assertFalse(ResilienceGuardian.isSchemaCircuitOpen())

        ResilienceGuardian.clearLastCrashSummary(context)
        assertEquals(null, ResilienceGuardian.getLastCrashSummary(context))
    }
}
