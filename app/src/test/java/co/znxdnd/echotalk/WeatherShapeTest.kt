package co.znxdnd.echotalk

import co.znxdnd.echotalk.weather.SnowSpriteKind
import co.znxdnd.echotalk.weather.WeatherSpriteAtlas
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WeatherShapeTest {

    @Test
    fun snowDistributionIs40Crystal35Fluffy25Dust() {
        val total = 200
        var crystals = 0
        var fluffy = 0
        var dust = 0
        for (i in 0 until total) {
            when (WeatherSpriteAtlas.classifySnowVariant(i, total)) {
                SnowSpriteKind.CRYSTAL -> crystals++
                SnowSpriteKind.FLUFFY -> fluffy++
                SnowSpriteKind.DUST -> dust++
            }
        }
        assertEquals(80, crystals)
        assertEquals(70, fluffy)
        assertEquals(50, dust)
    }

    @Test
    fun runtimeBitmapSpritesGenerateExpectedVariantCounts() {
        assertEquals(8, WeatherSpriteAtlas.SNOW_CRYSTAL_VARIANTS)
        assertEquals(4, WeatherSpriteAtlas.SNOW_FLUFFY_VARIANTS)
        assertEquals(4, WeatherSpriteAtlas.AUTUMN_LEAF_VARIANTS)

        for (i in 0 until WeatherSpriteAtlas.SNOW_CRYSTAL_VARIANTS) {
            val bmp = WeatherSpriteAtlas.createSnowCrystal(i)
            assertEquals(64, bmp.width)
            assertEquals(64, bmp.height)
        }
        for (i in 0 until WeatherSpriteAtlas.SNOW_FLUFFY_VARIANTS) {
            assertNotNull(WeatherSpriteAtlas.createFluffyFlake(i))
        }
        for (i in 0 until WeatherSpriteAtlas.AUTUMN_LEAF_VARIANTS) {
            assertNotNull(WeatherSpriteAtlas.createAutumnLeaf(i))
        }
        assertNotNull(WeatherSpriteAtlas.createSpringBlossom())
        assertNotNull(WeatherSpriteAtlas.createSoftMote(64))
    }
}
