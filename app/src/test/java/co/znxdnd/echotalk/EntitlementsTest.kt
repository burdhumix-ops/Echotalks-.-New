package co.znxdnd.echotalk

import co.znxdnd.echotalk.premium.AiQuotaDto
import co.znxdnd.echotalk.premium.Entitlements
import co.znxdnd.echotalk.premium.InMemoryPremiumCache
import co.znxdnd.echotalk.premium.PremiumLimitsDto
import co.znxdnd.echotalk.premium.PremiumRemoteSource
import co.znxdnd.echotalk.premium.PremiumRepository
import co.znxdnd.echotalk.premium.PremiumStatusDto
import co.znxdnd.echotalk.utils.AppDispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EntitlementsTest {
    @After
    fun tearDown() {
        AppDispatchers.resetForTesting()
    }

    @Test
    fun refreshStoresRemoteEntitlementsAndThrottlesForSixHours() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        AppDispatchers.setForTesting(dispatcher)
        var clock = 1_000_000L
        var calls = 0
        val cache = InMemoryPremiumCache()
        val remote = object : PremiumRemoteSource {
            override suspend fun fetch(): Entitlements {
                calls++
                return Entitlements(
                    status = PremiumStatusDto(active = true, plan = "monthly", endsAt = "2030-01-01T00:00:00Z"),
                    limits = Entitlements.PREMIUM_DEFAULT_LIMITS,
                    quota = AiQuotaDto(cap = 100, used = 4)
                )
            }
        }
        val repo = PremiumRepository(cache = cache, remote = remote, clock = { clock })
        assertFalse(repo.state.value.isPremium)

        val first = repo.refresh()
        assertTrue(first.isSuccess)
        assertTrue(repo.state.value.isPremium)
        assertEquals(96, repo.state.value.aiLeftToday)
        assertEquals(1, calls)

        // Within 6 hours: no second network call.
        clock += PremiumRepository.REFRESH_THROTTLE_MS - 1_000L
        repo.refresh()
        assertEquals(1, calls)

        // After 6 hours: refreshes again.
        clock += 2_000L
        repo.refresh()
        assertEquals(2, calls)
    }

    @Test
    fun freeDefaultsMatchServerContract() {
        val free = Entitlements.FREE
        assertEquals(5, free.limits.pinnedChats)
        assertEquals(5, free.limits.folders)
        assertEquals(3, free.limits.customThemes)
        assertEquals(10, free.limits.quickReplies)
        assertEquals(20, free.limits.scheduledMessages)
        assertEquals(6, free.limits.reactions)
        assertEquals(10, free.limits.stickerSets)
        assertEquals(5, free.limits.aiTranslationsPerDay)
        assertEquals(5, free.aiLeftToday)
    }
}
