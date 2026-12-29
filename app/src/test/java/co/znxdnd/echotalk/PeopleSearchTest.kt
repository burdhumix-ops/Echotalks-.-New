package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.PeopleSearchController
import co.znxdnd.echotalk.ui.components.PeopleSearchResult
import co.znxdnd.echotalk.ui.components.PeopleSearchSpecs
import co.znxdnd.echotalk.ui.components.PeopleSearchState
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PeopleSearchTest {

    @Test
    fun enforcesMinLengthDebounceAndAllStates() = runTest {
        assertEquals(300L, PeopleSearchSpecs.DEBOUNCE_MS)
        assertEquals(2, PeopleSearchSpecs.MIN_QUERY_LENGTH)
        assertEquals("Search by username or email", PeopleSearchSpecs.PLACEHOLDER)

        val emptyCtrl = PeopleSearchController { _, _ -> Result.success(emptyList()) }
        assertTrue(emptyCtrl.execute("") is PeopleSearchState.Idle)
        assertTrue(emptyCtrl.execute("a") is PeopleSearchState.TooShort)
        assertTrue(emptyCtrl.execute("ab") is PeopleSearchState.Empty)

        val foundCtrl = PeopleSearchController { q, limit ->
            assertEquals(20, limit)
            assertEquals("maya", q)
            Result.success(listOf(PeopleSearchResult(id = "u1", username = "maya", displayName = "Maya")))
        }
        val results = foundCtrl.execute("maya")
        assertTrue(results is PeopleSearchState.Results)
        assertEquals(1, (results as PeopleSearchState.Results).items.size)

        val rateLimitCtrl = PeopleSearchController { _, _ ->
            Result.failure(IllegalStateException("429 rate limit exceeded"))
        }
        assertTrue(rateLimitCtrl.execute("maya") is PeopleSearchState.RateLimited)

        val errorCtrl = PeopleSearchController { _, _ ->
            Result.failure(IllegalStateException("network offline"))
        }
        assertTrue(errorCtrl.execute("maya") is PeopleSearchState.Error)
    }
}
