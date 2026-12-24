package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.list.computeUnreadTotal
import org.junit.Assert.assertEquals
import org.junit.Test

class DerivedStateTest {

    private data class Row(val id: String, val unread: Int)

    @Test
    fun computeUnreadTotalSumsAndClampsNegativeCounts() {
        val rows = listOf(
            Row("c1", 3),
            Row("c2", 0),
            Row("c3", 7)
        )
        assertEquals(10, computeUnreadTotal(rows) { it.unread })

        val negativeRows = listOf(Row("c1", -5))
        assertEquals(0, computeUnreadTotal(negativeRows) { it.unread })
    }
}
