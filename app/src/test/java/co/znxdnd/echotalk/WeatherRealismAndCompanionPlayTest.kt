package co.znxdnd.echotalk

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.luminance
import co.znxdnd.echotalk.companion.ruby.RubyChatEngine
import co.znxdnd.echotalk.companion.ruby.RubyIntent
import co.znxdnd.echotalk.companion.ruby.RubyMood
import co.znxdnd.echotalk.companion.ruby.RubyState
import co.znxdnd.echotalk.companion.ruby.RubyWeatherPlay
import co.znxdnd.echotalk.companion.weather.CompanionCue
import co.znxdnd.echotalk.companion.weather.snowPlan
import co.znxdnd.echotalk.companion.weather.autumnPlan
import co.znxdnd.echotalk.companion.weather.springPlan
import co.znxdnd.echotalk.companion.weather.varyPlan
import co.znxdnd.echotalk.weather.ParticleField
import co.znxdnd.echotalk.weather.SnowSpriteKind
import co.znxdnd.echotalk.weather.WeatherKind
import co.znxdnd.echotalk.weather.WeatherSpriteAtlas
import co.znxdnd.echotalk.weather.WeatherTriggers
import co.znxdnd.echotalk.weather.weatherPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WeatherRealismAndCompanionPlayTest {

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun detailedSnowCrystalsAre128AndTrulyNonUniform() {
        assertEquals(16, WeatherSpriteAtlas.DETAILED_SNOW_CRYSTAL_VARIANTS)
        val hashes = mutableSetOf<Int>()
        for (i in 0 until WeatherSpriteAtlas.DETAILED_SNOW_CRYSTAL_VARIANTS) {
            val bmp = WeatherSpriteAtlas.createDetailedSnowCrystal(i)
            assertEquals(128, bmp.width)
            assertEquals(128, bmp.height)
            var nonEmpty = 0
            var hash = 17
            for (y in 0 until bmp.height step 4) {
                for (x in 0 until bmp.width step 4) {
                    val alpha = (bmp.getPixel(x, y) ushr 24) and 0xFF
                    if (alpha > 0) nonEmpty++
                    hash = 31 * hash + alpha
                }
            }
            assertTrue("Crystal variant $i should have visible pixels", nonEmpty > 40)
            hashes.add(hash)
            val soft = WeatherSpriteAtlas.detailedSnowBitmap(SnowSpriteKind.CRYSTAL, i, softened = true)
            assertEquals(128, soft.width)
            assertEquals(128, soft.height)
        }
        assertTrue(
            "Expected at least 12 distinct crystal pixel patterns, got ${hashes.size}",
            hashes.size >= 12
        )
    }

    @Test
    fun realisticSnowKindDistributionFavorsIntricateCrystals() {
        val counts = mutableMapOf<SnowSpriteKind, Int>()
        for (i in 0 until 100) {
            val k = WeatherSpriteAtlas.classifyRealisticSnowKind(i)
            counts[k] = (counts[k] ?: 0) + 1
        }
        val crystals = counts[SnowSpriteKind.CRYSTAL] ?: 0
        val fluffy = counts[SnowSpriteKind.FLUFFY] ?: 0
        val dust = counts[SnowSpriteKind.DUST] ?: 0
        assertEquals(72, crystals)
        assertEquals(18, fluffy)
        assertEquals(10, dust)
    }

    @Test
    fun weatherTriggersCoverExpandedSeasonalEmojiSet() {
        assertEquals(WeatherKind.SNOW, WeatherTriggers.primaryKind("❄️"))
        assertEquals(WeatherKind.SNOW, WeatherTriggers.primaryKind("🌨️"))
        assertEquals(WeatherKind.SNOW, WeatherTriggers.primaryKind("☃️"))
        assertEquals(WeatherKind.SNOW, WeatherTriggers.primaryKind("⛄"))
        assertEquals(WeatherKind.AUTUMN, WeatherTriggers.primaryKind("🍁"))
        assertEquals(WeatherKind.AUTUMN, WeatherTriggers.primaryKind("🍂"))
        assertEquals(WeatherKind.RAIN, WeatherTriggers.primaryKind("🌧️"))
        assertEquals(WeatherKind.RAIN, WeatherTriggers.primaryKind("🌦️"))
        assertEquals(WeatherKind.RAIN, WeatherTriggers.primaryKind("⛈️"))
        assertEquals(WeatherKind.RAIN, WeatherTriggers.primaryKind("💧"))
        assertEquals(WeatherKind.SPRING, WeatherTriggers.primaryKind("🌼"))
        assertEquals(WeatherKind.SPRING, WeatherTriggers.primaryKind("🌸"))
        assertEquals(WeatherKind.SPRING, WeatherTriggers.primaryKind("🌷"))
        assertEquals(WeatherKind.SPRING, WeatherTriggers.primaryKind("🌺"))
        assertEquals(WeatherKind.SUMMER, WeatherTriggers.primaryKind("🌞"))
        assertEquals(WeatherKind.SUMMER, WeatherTriggers.primaryKind("☀️"))
    }

    @Test
    fun particleFieldUsesMonotonicBackToFrontOrderAndDiversePhysics() {
        val field = ParticleField(WeatherKind.SNOW, count = 48, seed = 99L)
        var lastLayer = -1
        for (idx in field.drawOrderIndices) {
            val layer = field.particles[idx].layer
            assertTrue("Draw order must be far->mid->near, saw $layer after $lastLayer", layer >= lastLayer)
            lastLayer = layer
        }
        val sizes = field.particles.map { it.size }
        val minSize = sizes.minOrNull() ?: 0f
        val maxSize = sizes.maxOrNull() ?: 0f
        assertTrue("Snowflake sizes should span widely for depth illusion ($minSize..$maxSize)", maxSize - minSize >= 10f)
        assertTrue("Should include at least one foreground hero flake", field.particles.any { it.isHeroFlake })

        val swayFreqs = field.particles.map { it.swayFreq }.toSet()
        assertTrue("Each flake should drift independently", swayFreqs.size >= 20)

        val target = field.pickChaseTargetNormalized()
        assertNotNull("Snow particle field should expose a chaseable flake target", target)
        assertTrue(target!!.x in 0f..1f && target.y in 0f..1f)
    }

    @Test
    fun snowPaletteStaysBrightOnBothLightAndDarkThemes() {
        val darkSnow = weatherPalette(darkColorScheme()).getValue(WeatherKind.SNOW)
        val lightSnow = weatherPalette(lightColorScheme()).getValue(WeatherKind.SNOW)
        assertTrue("Dark theme snow must be bright", darkSnow.all { it.luminance() > 0.7f })
        assertTrue("Light theme snow must stay frost-bright (never dark specks)", lightSnow.all { it.luminance() > 0.45f })
    }

    @Test
    fun aidenSnowAutumnAndSpringPlansIncludePlayfulChaseAndCatchPop() {
        val snow = varyPlan(snowPlan(Offset(140f, 220f), Offset(0.42f, 0.58f)), "msg-snow-1")
        assertTrue(snow.any { it.cue == CompanionCue.Chase })
        assertTrue(snow.any { it.cue == CompanionCue.SmallJump })
        assertTrue(snow.any { it.cue is CompanionCue.CatchPop })
        assertTrue(snow.any { it.cue == CompanionCue.ProudBounce })
        assertTrue("Snow reaction must stay within 7s window", snow.sumOf { it.holdMs + it.anticipationMs } <= 7_000L)

        val autumn = autumnPlan(Offset(120f, 200f), Offset(0.6f, 0.6f))
        assertTrue(autumn.any { it.cue is CompanionCue.CatchPop })

        val spring = springPlan(Offset(160f, 240f), Offset(0.55f, 0.62f))
        assertTrue(spring.any { it.cue is CompanionCue.CatchPop })
    }

    @Test
    fun rubyRecognizesSnowflakeAndPlansBoundedChaseAndCatch() {
        assertEquals(RubyIntent.WEATHER, RubyChatEngine.classify("❄️"))
        assertEquals(RubyIntent.WEATHER, RubyChatEngine.classify("Look it's snowing ☃️"))
        assertEquals(RubyIntent.WEATHER, RubyChatEngine.classify("🍁 autumn!"))
        assertEquals(RubyIntent.WEATHER, RubyChatEngine.classify("🌸"))

        val reply = RubyChatEngine.reply("❄️", RubyState(), RubyMood.CALM)
        assertEquals(RubyIntent.WEATHER, reply.intent)
        assertTrue("Ruby should mention chasing/catching snowflakes", reply.text.contains("snow", ignoreCase = true))

        val normalPlan = RubyWeatherPlay.plan(WeatherKind.SNOW, reduceMotion = false, batterySaver = false)
        assertTrue(normalPlan.any { it.bodyAction == "Run" })
        assertTrue(normalPlan.any { it.bodyAction == "Hop" })
        assertTrue(normalPlan.any { it.emitCatchSparkle })
        assertTrue(normalPlan.all { it.offsetXFraction in -RubyWeatherPlay.MAX_OFFSET_X_FRACTION..RubyWeatherPlay.MAX_OFFSET_X_FRACTION })
        assertTrue(normalPlan.all { it.offsetYDp in -RubyWeatherPlay.MAX_HOP_UP_DP..0f })

        val reduced = RubyWeatherPlay.plan(WeatherKind.SNOW, reduceMotion = true, batterySaver = false)
        assertEquals(1, reduced.size)
        assertEquals(0f, reduced.first().offsetXFraction, 0.0001f)
        assertEquals(false, reduced.first().emitCatchSparkle)

        val saver = RubyWeatherPlay.plan(WeatherKind.SNOW, reduceMotion = false, batterySaver = true)
        assertTrue(saver.sumOf { it.holdMs } < normalPlan.sumOf { it.holdMs })
    }
}
