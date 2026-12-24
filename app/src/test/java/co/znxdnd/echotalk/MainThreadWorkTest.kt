package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.list.sortInBackground
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class MainThreadWorkTest {

    private data class TimedItem(val id: String, val timestamp: Long)

    @Test
    fun sortInBackgroundRunsOnProvidedDispatcherAndSortsChronologically() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val unsorted = listOf(
            TimedItem("c", 300L),
            TimedItem("a", 100L),
            TimedItem("b", 200L)
        )

        val sorted = sortInBackground(unsorted, dispatcher = dispatcher) { it.timestamp }
        assertEquals(listOf("a", "b", "c"), sorted.map { it.id })
    }
}
