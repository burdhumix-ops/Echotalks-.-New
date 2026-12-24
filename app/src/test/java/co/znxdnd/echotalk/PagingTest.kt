package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.list.DEFAULT_HISTORY_PAGE_SIZE
import co.znxdnd.echotalk.data.list.DEFAULT_PAGING_PREFETCH_OFFSET
import co.znxdnd.echotalk.data.list.shouldLoadOlderPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PagingTest {

    @Test
    fun pagingDefaultsAndPrefetchThresholdTriggerAccurately() {
        assertEquals(50, DEFAULT_HISTORY_PAGE_SIZE)
        assertEquals(10, DEFAULT_PAGING_PREFETCH_OFFSET)

        assertTrue(
            shouldLoadOlderPage(
                lastVisibleIndex = 40,
                totalCount = 50,
                hasMore = true,
                loadingOlder = false
            )
        )
        assertFalse(
            shouldLoadOlderPage(
                lastVisibleIndex = 39,
                totalCount = 50,
                hasMore = true,
                loadingOlder = false
            )
        )
        assertFalse(
            shouldLoadOlderPage(
                lastVisibleIndex = 45,
                totalCount = 50,
                hasMore = false,
                loadingOlder = false
            )
        )
        assertFalse(
            shouldLoadOlderPage(
                lastVisibleIndex = 45,
                totalCount = 50,
                hasMore = true,
                loadingOlder = true
            )
        )
    }
}
