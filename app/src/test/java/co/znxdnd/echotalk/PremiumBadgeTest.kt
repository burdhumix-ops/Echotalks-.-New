package co.znxdnd.echotalk

import co.znxdnd.echotalk.premium.BadgeCache
import co.znxdnd.echotalk.premium.PremiumBadgeRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PremiumBadgeTest {
    @Test
    fun cachesBadgeLookupsForTenMinutes() {
        val cache = BadgeCache(ttlMs = 600_000L)
        cache.put("u1", true, now = 1_000L)
        assertEquals(true, cache.get("u1", now = 300_000L))
        assertNull(cache.get("u1", now = 601_000L))
    }

    @Test
    fun repositoryFetchesLazilyOnlyWhenCacheMisses() = runTest {
        PremiumBadgeRepository.cache.clear()
        var calls = 0
        val fetcher: suspend (String) -> Boolean = { calls++; true }
        assertTrue(PremiumBadgeRepository.shouldShowBadge("u42", nowMs = 1_000L, fetcher = fetcher))
        assertTrue(PremiumBadgeRepository.shouldShowBadge("u42", nowMs = 2_000L, fetcher = fetcher))
        assertEquals(1, calls)
    }
}
