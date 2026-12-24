package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.isRtlLocale
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RtlTest {
    @Test
    fun detectsRightToLeftLocales() {
        assertTrue(isRtlLocale("ar"))
        assertTrue(isRtlLocale("he-IL"))
        assertTrue(isRtlLocale("fa"))
        assertTrue(isRtlLocale("ur"))
        assertFalse(isRtlLocale("en-US"))
        assertFalse(isRtlLocale("ja-JP"))
    }
}
