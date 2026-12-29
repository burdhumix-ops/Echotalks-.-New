package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.screens.profile.ProfileTabKind
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabRules
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabSpecs
import co.znxdnd.echotalk.ui.screens.profile.TabPageCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TabPagingTest {

    @Test
    fun enforcesThirtyItemPageSizeAndFiveMinuteCacheTtl() {
        assertEquals(30, ProfileTabSpecs.PAGE_SIZE)
        assertEquals(5L * 60L * 1000L, ProfileTabSpecs.CACHE_TTL_MS)

        assertFalse(ProfileTabRules.shouldLoadNextPage(lastVisibleIndex = 10, totalLoaded = 30))
        assertTrue(ProfileTabRules.shouldLoadNextPage(lastVisibleIndex = 26, totalLoaded = 30))

        var now = 1_000_000L
        val cache = TabPageCache<String>(clockMs = { now })
        cache.put(ProfileTabKind.PHOTOS, listOf("p1", "p2"))
        assertNotNull(cache.getValid(ProfileTabKind.PHOTOS))

        now += 4L * 60L * 1000L
        assertNotNull(cache.getValid(ProfileTabKind.PHOTOS))

        now += 2L * 60L * 1000L
        assertNull(cache.getValid(ProfileTabKind.PHOTOS))
    }
}
