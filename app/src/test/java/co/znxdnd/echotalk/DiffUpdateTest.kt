package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.list.diffIds
import org.junit.Assert.assertTrue
import org.junit.Test

class DiffUpdateTest {

    @Test
    fun identicalListsYieldEmptyDiff() {
        val ids = listOf("a", "b", "c")
        val diff = diffIds(ids, ids)
        assertTrue(diff.added.isEmpty())
        assertTrue(diff.removed.isEmpty())
    }
}
