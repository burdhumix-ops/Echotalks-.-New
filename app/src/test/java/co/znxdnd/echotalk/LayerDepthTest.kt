package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.theme.FAR_LAYER_SHIFT_DP
import co.znxdnd.echotalk.ui.theme.MIDDLE_LAYER_SHIFT_DP
import co.znxdnd.echotalk.ui.theme.NEAR_LAYER_MAX_ROTATION_DEG
import co.znxdnd.echotalk.ui.theme.NEAR_LAYER_SHIFT_DP
import co.znxdnd.echotalk.ui.theme.clampNearRotationDeg
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LayerDepthTest {

    @Test
    fun layerShiftsStrictlyDecreaseFarToNear() {
        assertEquals(22f, FAR_LAYER_SHIFT_DP, 0.001f)
        assertEquals(12f, MIDDLE_LAYER_SHIFT_DP, 0.001f)
        assertEquals(6f, NEAR_LAYER_SHIFT_DP, 0.001f)
        assertTrue(FAR_LAYER_SHIFT_DP > MIDDLE_LAYER_SHIFT_DP)
        assertTrue(MIDDLE_LAYER_SHIFT_DP > NEAR_LAYER_SHIFT_DP)
    }

    @Test
    fun nearLayerRotationNeverExceeds6Degrees() {
        assertTrue(NEAR_LAYER_MAX_ROTATION_DEG <= 6f)
        assertEquals(6f, clampNearRotationDeg(18f), 0.001f)
        assertEquals(-6f, clampNearRotationDeg(-18f), 0.001f)
    }
}
