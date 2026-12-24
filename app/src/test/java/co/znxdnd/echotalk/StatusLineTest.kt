package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.validateStatusLine
import org.junit.Assert.assertEquals
import org.junit.Test

class StatusLineTest {
    @Test
    fun truncatesStatusLineToSixtyCharacters() {
        val longText = "a".repeat(85)
        val result = validateStatusLine("  $longText  ")
        assertEquals(60, result.length)
    }
}
