package co.znxdnd.echotalk

import androidx.compose.ui.graphics.Color
import co.znxdnd.echotalk.ui.components.part2.BIO_COLLAPSED_MAX_LINES
import co.znxdnd.echotalk.ui.components.part2.BIO_EXPAND_THRESHOLD
import co.znxdnd.echotalk.ui.components.part2.contrastRatio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileTextLayoutTest {
    @Test
    fun bioScrimProvidesAtLeast45To1ContrastForWhiteText() {
        // 0xD9 alpha black (~85%) over white worst-case background yields very dark gray (~0x26)
        val worstCaseBehindText = Color(0xFF262626)
        val ratio = contrastRatio(Color.White, worstCaseBehindText)
        assertTrue("Expected contrast >= 4.5:1, got $ratio", ratio >= 4.5f)
        assertEquals(3, BIO_COLLAPSED_MAX_LINES)
        assertEquals(140, BIO_EXPAND_THRESHOLD)
    }
}
