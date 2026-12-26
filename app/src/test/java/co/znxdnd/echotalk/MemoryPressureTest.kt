package co.znxdnd.echotalk

import android.content.ComponentCallbacks2
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.core.cache.BoundedCache
import co.znxdnd.echotalk.core.cache.CacheRegistry
import co.znxdnd.echotalk.core.cache.EchoMemoryGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = EchoTalkApplication::class)
class MemoryPressureTest {

    @Test
    @Suppress("DEPRECATION")
    fun onTrimMemoryHalvesCachesAtCriticalAndClearsAtComplete() {
        val context = ApplicationProvider.getApplicationContext<EchoTalkApplication>()
        val cache = BoundedCache<Int, String>(maxEntries = 100)
        for (i in 0 until 100) cache.put(i, "value_$i")
        CacheRegistry.register("memory_pressure_test", cache)

        var heavyReleased = false
        val guard = EchoMemoryGuard(context) { heavyReleased = true }
        try {
            guard.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL)
            assertEquals(50, cache.cacheSize())
            assertTrue(!heavyReleased)

            guard.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_COMPLETE)
            assertEquals(0, cache.cacheSize())
            assertTrue(heavyReleased)
        } finally {
            CacheRegistry.unregister("memory_pressure_test")
        }
    }
}
