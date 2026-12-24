package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.part2.shouldAutoScrollOnNewMessage
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoScrollTest {
    @Test
    fun scrollsOnlyWhenReaderIsAtBottomOtherwiseShowsPill() {
        assertTrue(shouldAutoScrollOnNewMessage(isAtBottom = true))
        assertFalse(shouldAutoScrollOnNewMessage(isAtBottom = false))
    }
}
