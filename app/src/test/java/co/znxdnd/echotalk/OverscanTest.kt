package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.theme.FAR_LAYER_SHIFT_DP
import co.znxdnd.echotalk.ui.theme.overscanZoom
import org.junit.Assert.assertTrue
import org.junit.Test

class OverscanTest {

    @Test
    fun phone360x760With22dpShiftCoversEdgesAndStaysUnder1_15() {
        val zoom = overscanZoom(maxShiftPx = FAR_LAYER_SHIFT_DP, widthPx = 360f, heightPx = 760f)
        val requiredCover = 1f + 2f * (22f / 360f)
        assertTrue("Expected zoom=$zoom >= $requiredCover", zoom >= requiredCover)
        assertTrue("Expected zoom=$zoom < 1.15", zoom < 1.15f)
    }
}
