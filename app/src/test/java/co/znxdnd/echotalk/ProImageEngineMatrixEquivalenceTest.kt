package co.znxdnd.echotalk

import co.znxdnd.echotalk.image.ColorAdjustments
import co.znxdnd.echotalk.image.FilterPreset
import co.znxdnd.echotalk.image.ProImageEngine
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = EchoTalkApplication::class)
class ProImageEngineMatrixEquivalenceTest {

    @Test
    fun `buildColorMatrix matches exact pre-change baseline for 5 fixed adjustment sets`() {
        val setsAndBaselines = listOf(
            ColorAdjustments() to floatArrayOf(
                1.0f, 0.0f, 0.0f, 0.0f, 0.0f,
                0.0f, 1.0f, 0.0f, 0.0f, 0.0f,
                0.0f, 0.0f, 1.0f, 0.0f, 0.0f,
                0.0f, 0.0f, 0.0f, 1.0f, 0.0f
            ),
            ColorAdjustments(
                filterPreset = FilterPreset.VIVID,
                filterIntensity = 0.85f,
                warmth = 0.35f,
                contrast = 1.15f
            ) to floatArrayOf(
                1.6840147f, -0.31411478f, -0.031631134f, 0.0f, -25.291245f,
                -0.08861311f, 1.3858666f, -0.029953727f, 0.0f, -30.304398f,
                -0.08365078f, -0.28079957f, 1.5607816f, 0.0f, -35.31755f,
                0.0f, 0.0f, 0.0f, 1.0f, 0.0f
            ),
            ColorAdjustments(
                filterPreset = FilterPreset.NOIR,
                filterIntensity = 1.0f,
                exposure = -0.2f,
                contrast = 1.25f
            ) to floatArrayOf(
                0.3408f, 1.1439999f, 0.11519999f, 0.0f, -94.799995f,
                0.3408f, 1.1439999f, 0.11519999f, 0.0f, -94.799995f,
                0.3408f, 1.1439999f, 0.11519998f, 0.0f, -94.799995f,
                0.0f, 0.0f, 0.0f, 1.0f, 0.0f
            ),
            ColorAdjustments(
                filterPreset = FilterPreset.MATTE_PASTEL,
                filterIntensity = 0.6f,
                saturation = 1.3f,
                tint = -0.4f
            ) to floatArrayOf(
                1.0863981f, -0.12214018f, -0.012517155f, 0.0f, 11.03148f,
                -0.03434821f, 0.9446077f, -0.011816194f, 0.0f, 4.141077f,
                -0.035854165f, -0.12035553f, 1.1235504f, 0.0f, 12.59148f,
                0.0f, 0.0f, 0.0f, 1.0f, 0.0f
            ),
            ColorAdjustments(
                filterPreset = FilterPreset.GOLDEN_HOUR,
                filterIntensity = 0.9f,
                exposure = 0.25f,
                warmth = 0.5f,
                tint = 0.2f,
                saturation = 1.2f,
                contrast = 1.08f
            ) to floatArrayOf(
                1.5155869f, -0.11205026f, -0.014075186f, 0.0f, 29.830359f,
                -0.02157042f, 1.2136422f, -0.013397492f, 0.0f, 14.486978f,
                -0.051496908f, -0.14910464f, 0.9871743f, 0.0f, -13.452698f,
                0.0f, 0.0f, 0.0f, 1.0f, 0.0f
            )
        )

        setsAndBaselines.forEachIndexed { idx, (adj, expected) ->
            val actual = ProImageEngine.buildColorMatrix(adj)
            assertArrayEquals("Matrix mismatch on baseline set #$idx", expected, actual, 0.00001f)
        }
    }

    @Test
    fun `brightness and fade adjust matrix cleanly and update isIdentity`() {
        val bright = ColorAdjustments(brightness = 0.4f)
        assertFalse(bright.isIdentity)
        val brightMat = ProImageEngine.buildColorMatrix(bright)
        assertTrue(brightMat[4] > 0f && brightMat[9] > 0f && brightMat[14] > 0f)

        val faded = ColorAdjustments(fade = 0.5f)
        assertFalse(faded.isIdentity)
        val fadedMat = ProImageEngine.buildColorMatrix(faded)
        assertTrue(fadedMat[0] < 1f && fadedMat[4] > 0f)
    }
}
