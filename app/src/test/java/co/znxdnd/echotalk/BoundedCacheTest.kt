package co.znxdnd.echotalk

import co.znxdnd.echotalk.core.cache.BoundedCache
import co.znxdnd.echotalk.core.cache.CacheRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BoundedCacheTest {

    @Test
    fun evictsLeastRecentlyUsedEntriesAtCap() {
        val cache = BoundedCache<String, Int>(maxEntries = 300)
        for (i in 0 until 450) {
            cache.put("key_$i", i)
        }
        assertEquals(300, cache.cacheSize())
        assertFalse(cache.containsKey("key_0"))
        assertFalse(cache.containsKey("key_149"))
        assertTrue(cache.containsKey("key_150"))
        assertTrue(cache.containsKey("key_449"))
    }

    @Test
    fun recentReadsRefreshLruOrderBeforeEviction() {
        val cache = BoundedCache<String, String>(maxEntries = 3)
        cache.put("a", "first")
        cache.put("b", "second")
        cache.put("c", "third")
        assertEquals("first", cache.get("a"))
        cache.put("d", "fourth")

        assertTrue(cache.containsKey("a"))
        assertFalse(cache.containsKey("b"))
        assertNull(cache.get("b"))
        assertTrue(cache.containsKey("c"))
        assertTrue(cache.containsKey("d"))
    }

    @Test
    fun cacheRegistryTrimsAllRegisteredCachesProportionally() {
        val cache = BoundedCache<Int, Int>(maxEntries = 20)
        for (i in 1..20) cache.put(i, i)
        CacheRegistry.register("bounded_cache_test", cache)
        try {
            CacheRegistry.trimAll(0.5f)
            assertEquals(10, cache.cacheSize())
            CacheRegistry.clearAll()
            assertEquals(0, cache.cacheSize())
        } finally {
            CacheRegistry.unregister("bounded_cache_test")
        }
    }
}
