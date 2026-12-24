package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.list.diffIds
import org.junit.Assert.assertEquals
import org.junit.Test

class ListKeysTest {

    @Test
    fun stableIdsProduceExactAddedAndRemovedSetsWithoutDuplicates() {
        val oldIds = listOf("m1", "m2", "m3")
        val newIds = listOf("m2", "m3", "m4", "m5")
        val diff = diffIds(oldIds, newIds)

        assertEquals(listOf("m4", "m5"), diff.added)
        assertEquals(listOf("m1"), diff.removed)
    }
}
