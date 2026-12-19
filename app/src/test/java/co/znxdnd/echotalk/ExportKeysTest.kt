package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.privacy.ExportKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportKeysTest {

    @Test
    fun exportReaderAcceptsExactSixteenTopLevelServerKeys() {
        assertEquals(16, ExportKeys.REQUIRED_TOP_LEVEL_KEYS.size)
        val entries = ExportKeys.REQUIRED_TOP_LEVEL_KEYS.joinToString(",") { "\"$it\":{}" }
        val validJson = "{$entries}"
        assertTrue(ExportKeys.hasExactRequiredKeys(validJson))
        assertTrue(ExportKeys.hasAllRequiredKeys(validJson))

        assertFalse(ExportKeys.hasExactRequiredKeys("""{"generated_at":"2026-01-01","profile":{}}"""))
    }
}
