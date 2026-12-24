package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.list.diffIds
import org.junit.Assert.assertEquals
import org.junit.Test

class RowMoveTest {

    @Test
    fun reorderedRowsKeepIdenticalMembershipWithoutPhantomAddOrRemove() {
        val before = listOf("r1", "r2", "r3")
        val after = listOf("r3", "r1", "r2")
        val diff = diffIds(before, after)
        assertEquals(emptyList<String>(), diff.added)
        assertEquals(emptyList<String>(), diff.removed)
    }
}
