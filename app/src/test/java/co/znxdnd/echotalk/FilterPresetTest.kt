package co.znxdnd.echotalk.data.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FilterPresetTest {

    @Test
    fun catalogHasAtLeastTwelveNamedFilters() {
        assertTrue(FilterPresets.ALL.size >= 12)
        assertTrue(FilterPresets.ALL.all { it.id.isNotBlank() && it.name.isNotBlank() })
        assertEquals(FilterPresets.ALL.size, FilterPresets.ALL.map { it.id }.toSet().size)
    }

    @Test
    fun zeroIntensityMatchesBaseAdjustments() {
        val adj = ColorAdjustmentsDoc(brightness = 12, contrast = -5, saturation = 8, warmth = 3)
        val combined = FilterPresets.combineAdjustments("vivid", intensity = 0, adjustments = adj)
        assertEquals(adj, combined)
    }

    @Test
    fun intensityScalesAndClampsCombinedAdjustments() {
        val combined = FilterPresets.combineAdjustments(
            filterId = "noir_mono",
            intensity = 100,
            adjustments = ColorAdjustmentsDoc(saturation = -50)
        )
        assertEquals(-100, combined.saturation)
    }

    @Test
    fun colorMatrixReturnsTwentyFloatsAndIdentityForOriginal() {
        val m = FilterPresets.buildColorMatrix("original", 100, ColorAdjustmentsDoc())
        assertEquals(20, m.size)
        assertEquals(1f, m[0], 0.001f)
        assertEquals(1f, m[6], 0.001f)
        assertEquals(1f, m[12], 0.001f)
        assertEquals(1f, m[18], 0.001f)
        assertEquals(0f, m[4], 0.001f)
    }
}
