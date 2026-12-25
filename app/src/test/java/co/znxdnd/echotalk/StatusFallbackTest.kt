package co.znxdnd.echotalk

import co.znxdnd.echotalk.premium.Entitlements
import co.znxdnd.echotalk.premium.InMemoryPremiumCache
import co.znxdnd.echotalk.premium.PremiumRemoteSource
import co.znxdnd.echotalk.premium.PremiumRepository
import co.znxdnd.echotalk.utils.AppDispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class StatusFallbackTest {
    @After
    fun tearDown() {
        AppDispatchers.resetForTesting()
    }

    @Test
    fun fallsBackToFreeWhenRemoteFailsAndNoCacheExists() = runTest {
        AppDispatchers.setForTesting(StandardTestDispatcher(testScheduler))
        val failingRemote = object : PremiumRemoteSource {
            override suspend fun fetch(): Entitlements = throw IllegalStateException("offline")
        }
        val repo = PremiumRepository(cache = InMemoryPremiumCache(), remote = failingRemote)
        val result = repo.refresh(force = true)
        assertFalse(result.isSuccess)
        assertEquals(Entitlements.FREE, repo.state.value)
    }
}
