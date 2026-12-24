package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.motion.sharedContainerKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ContainerTransformTest {

    @Test
    fun sharedContainerKeysAreStableAndUniquePerId() {
        assertEquals("container-c1", sharedContainerKey("c1"))
        assertNotEquals(sharedContainerKey("c1"), sharedContainerKey("c2"))
    }
}
