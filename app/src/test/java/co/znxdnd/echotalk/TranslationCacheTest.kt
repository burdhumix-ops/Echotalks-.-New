package co.znxdnd.echotalk

import co.znxdnd.echotalk.translation.TranslationCache
import co.znxdnd.echotalk.translation.translationKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TranslationCacheTest {
    @Test
    fun evictsOldestEntryWhenExceedingMaxEntries() {
        val cache = TranslationCache(maxEntries = 3)
        cache.put(translationKey("en", "a"), "A")
        cache.put(translationKey("en", "b"), "B")
        cache.put(translationKey("en", "c"), "C")
        // Touch 'a' so 'b' becomes least recently used.
        assertEquals("A", cache.get(translationKey("en", "a")))
        cache.put(translationKey("en", "d"), "D")

        assertEquals(3, cache.size())
        assertNull(cache.get(translationKey("en", "b")))
        assertEquals("A", cache.get(translationKey("en", "a")))
        assertEquals("D", cache.get(translationKey("en", "d")))
    }

    @Test
    fun keySeparatesLanguageAndText() {
        assertEquals("es|hello", translationKey("es", "hello"))
    }
}
