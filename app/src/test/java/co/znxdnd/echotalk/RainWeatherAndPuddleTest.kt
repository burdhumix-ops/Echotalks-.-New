package co.znxdnd.echotalk

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import co.znxdnd.echotalk.companion.ruby.RubyChatEngine
import co.znxdnd.echotalk.companion.ruby.RubyIntent
import co.znxdnd.echotalk.companion.ruby.RubyMood
import co.znxdnd.echotalk.companion.ruby.RubyState
import co.znxdnd.echotalk.companion.ruby.RubyWeatherPlay
import co.znxdnd.echotalk.companion.weather.CompanionCue
import co.znxdnd.echotalk.companion.weather.rainPlan
import co.znxdnd.echotalk.companion.weather.rainPuddleAftermathPlan
import co.znxdnd.echotalk.weather.RainPhysicsSimulation
import co.znxdnd.echotalk.weather.RainVariant
import co.znxdnd.echotalk.weather.WeatherKind
import co.znxdnd.echotalk.weather.extractNormalizedRainSurfaces
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RainWeatherAndPuddleTest {

    @Test
    fun rainVariantsCycleAcrossConsecutiveTriggersAndRespectEmojiHints() {
        assertEquals(RainVariant.CAR_WINDSHIELD, RainVariant.pickForTrigger("🌧️", 0))
        assertEquals(RainVariant.SUNSHOWER_MIST, RainVariant.pickForTrigger("🌧️", 1))
        assertEquals(RainVariant.TWILIGHT_CLOUDBURST, RainVariant.pickForTrigger("🌧️", 2))
        assertEquals(RainVariant.CAR_WINDSHIELD, RainVariant.pickForTrigger("🌧️", 3))

        assertEquals(RainVariant.SUNSHOWER_MIST, RainVariant.pickForTrigger("🌦️", 0))
        assertEquals(RainVariant.TWILIGHT_CLOUDBURST, RainVariant.pickForTrigger("⛈️", 0))
        assertEquals(RainVariant.CAR_WINDSHIELD, RainVariant.pickForTrigger("💧", 0))

        val first = RainVariant.pickForTrigger("🌧️", 0)
        val second = RainVariant.pickForTrigger("🌧️", 1)
        val third = RainVariant.pickForTrigger("🌧️", 2)
        assertEquals(3, setOf(first, second, third).size)
    }

    @Test
    fun nonLoopingRainProgressesThroughStormThenTapersToEvaporatingAftermathPuddle() {
        val sim = RainPhysicsSimulation(RainVariant.CAR_WINDSHIELD, count = 48, seed = 108L)
        val bottomBar = Rect(0.04f, 0.90f, 0.96f, 0.98f)

        // 0 -> 3.0s: clouds roll in & storm peaks, water collects onto bottom bar
        repeat(100) {
            sim.step(
                dtSec = 0.03f,
                obstacles = emptyList(),
                bottomBarRect = bottomBar,
                puddleOnlyAftermath = false
            )
        }
        assertTrue("Clouds should be visible at peak shower", sim.cloudPresence > 0.7f)
        assertTrue("Raindrops should have accumulated bottom-bar puddle", sim.puddleLevel > 0.05f)
        assertTrue("Rain streaks should be actively falling", sim.streaks.any { it.active })

        // 3.0 -> 7.0s: storm naturally winds down without flat looping
        repeat(134) {
            sim.step(
                dtSec = 0.03f,
                obstacles = emptyList(),
                bottomBarRect = bottomBar,
                puddleOnlyAftermath = false
            )
        }
        val peakAfterStorm = sim.puddleLevel
        assertTrue("Puddle should retain water as storm ends", peakAfterStorm >= 0.1f)

        // 7.0 -> 9.6s: lingering puddle aftermath (no fresh falling rain, clouds clear, companion stomp!)
        var sawSplashPhysics = false
        repeat(86) { idx ->
            sim.step(
                dtSec = 0.03f,
                obstacles = emptyList(),
                bottomBarRect = bottomBar,
                puddleOnlyAftermath = true,
                incomingSplashes = if (idx == 20) listOf(1L to 0.5f) else emptyList()
            )
            if (idx == 22 && (sim.surfaceRipples.isNotEmpty() || sim.splashDrops.isNotEmpty())) {
                sawSplashPhysics = true
            }
        }
        assertTrue("Clouds must clear during aftermath", sim.cloudPresence < 0.05f)
        assertTrue("Puddle stays playable for companion stomp splashes", sim.puddleLevel >= 0.32f)
        assertTrue("Stomp splash must produce ballistic droplets or ripples", sawSplashPhysics)
        assertTrue("No new rain streaks respawn in aftermath", sim.streaks.none { it.active && it.y < 0f })

        // 9.6 -> 12.6s: gentle evaporation clears puddle cleanly without abrupt pop
        repeat(100) {
            sim.step(
                dtSec = 0.03f,
                obstacles = emptyList(),
                bottomBarRect = bottomBar,
                puddleOnlyAftermath = true
            )
        }
        assertTrue("Puddle should evaporate toward 0 after ~12s", sim.puddleLevel < 0.05f)
    }

    @Test
    fun raindropsCollideWithUiMessageCardsDeflectAroundCornersAndCollectAtBottomBar() {
        val sim = RainPhysicsSimulation(RainVariant.TWILIGHT_CLOUDBURST, count = 42, seed = 77L)
        val bubbleObstacle = Rect(0.18f, 0.42f, 0.72f, 0.54f)
        val bottomBar = Rect(0.05f, 0.91f, 0.95f, 0.99f)

        // Force a foreground streak to cross top center of bubbleObstacle, and one near rounded corner
        val centerDrop = sim.streaks.first { it.layer == 2 }
        centerDrop.x = 0.45f
        centerDrop.prevY = 0.40f
        centerDrop.y = 0.415f
        centerDrop.vx = 0f
        centerDrop.vy = 1.1f

        val cornerDrop = sim.streaks.first { it.layer == 1 }
        cornerDrop.x = 0.19f // within left rounded corner margin
        cornerDrop.prevY = 0.40f
        cornerDrop.y = 0.415f
        cornerDrop.vx = 0f
        cornerDrop.vy = 0.9f

        sim.step(
            dtSec = 0.02f,
            obstacles = listOf(bubbleObstacle),
            bottomBarRect = bottomBar,
            puddleOnlyAftermath = false
        )

        assertFalse("Center-hitting foreground drop must splash and terminate on card top", centerDrop.active)
        assertTrue("Card impact must spawn ripple at card top", sim.surfaceRipples.any { kotlin.math.abs(it.y - bubbleObstacle.top) < 0.02f })
        assertTrue("Card impact must spawn splash micro-droplets", sim.splashDrops.isNotEmpty())
        assertTrue("Corner drop should deflect outward instead of stopping", cornerDrop.x < bubbleObstacle.left || cornerDrop.vx < 0f)
    }

    @Test
    fun surfaceExtractorSkipsOversizedContainersAndNormalizesBubblesAndBottomBar() {
        val snapshot = extractNormalizedRainSurfaces(
            rawSurfaceBounds = listOf(
                "full_width_container" to Rect(0f, 100f, 1080f, 1800f),
                "dm_text_bubble_1" to Rect(80f, 500f, 640f, 650f),
                "room_text_bubble_2" to Rect(420f, 750f, 980f, 920f),
                "room_composer_box_surface" to Rect(24f, 1800f, 1056f, 1980f)
            ),
            overlayOriginInRoot = Offset(0f, 100f),
            overlaySize = Size(1080f, 1900f),
            bottomBarSurfaceId = "room_composer_box_surface"
        )

        assertEquals(2, snapshot.obstacles.size)
        assertNotNull(snapshot.bottomBarRect)
        val barTop = snapshot.bottomBarRect!!.top
        assertTrue("Bottom bar top should map accurately (~0.895), got $barTop", barTop in 0.85f..0.95f)
    }

    @Test
    fun carGlassDropletsCondenseSlideCoalesceAndLeaveWetTrails() {
        val sim = RainPhysicsSimulation(RainVariant.CAR_WINDSHIELD, count = 30, seed = 11L)
        // Step normally so windshield droplets condense, pass critical mass, and slide
        repeat(65) {
            sim.step(
                dtSec = 0.04f,
                obstacles = emptyList(),
                bottomBarRect = null,
                puddleOnlyAftermath = false
            )
        }
        assertTrue("Glass droplets should form on windshield", sim.glassDroplets.isNotEmpty())
        assertTrue(
            "Over time droplets gain mass and begin sliding down glass leaving trails",
            sim.glassDroplets.any { it.sliding || it.trail.isNotEmpty() || it.mass >= 0.4f }
        )

        // Verify a sliding heavy droplet catches and coalesces with a smaller droplet ahead
        sim.glassDroplets.forEach { it.active = false; it.trail.clear() }
        val big = sim.glassDroplets.first()
        big.active = true
        big.x = 0.50f
        big.y = 0.40f
        big.mass = 1.1f
        big.vy = 0.25f
        big.sliding = true
        val small = sim.glassDroplets[1]
        small.active = true
        small.x = 0.502f
        small.y = 0.412f
        small.mass = 0.35f
        small.vy = 0f
        small.sliding = false

        sim.step(
            dtSec = 0.04f,
            obstacles = emptyList(),
            bottomBarRect = null,
            puddleOnlyAftermath = false
        )

        assertTrue("Coalesced drop should gain mass from absorbed bead", big.mass > 1.25f)
        assertTrue("Sliding drop should leave a wet trail sample", big.trail.isNotEmpty())
    }

    @Test
    fun aidenAndRubyReactAndSplashInPuddlesAcrossAllRainVariants() {
        val aidenStorm = rainPlan(puddleX = 0.52f)
        val aidenAfter = rainPuddleAftermathPlan(puddleX = 0.52f)
        assertTrue(aidenStorm.any { it.cue is CompanionCue.PuddleSplash })
        assertTrue(aidenAfter.any { it.cue is CompanionCue.PuddleSplash })
        assertTrue(aidenAfter.sumOf { it.holdMs + it.anticipationMs } <= 5_400L)

        val sun = RubyWeatherPlay.plan(WeatherKind.RAIN, rainVariant = RainVariant.SUNSHOWER_MIST)
        val storm = RubyWeatherPlay.plan(WeatherKind.RAIN, rainVariant = RainVariant.TWILIGHT_CLOUDBURST)
        val glass = RubyWeatherPlay.plan(WeatherKind.RAIN, rainVariant = RainVariant.CAR_WINDSHIELD)
        assertNotEquals(sun, storm)
        assertNotEquals(storm, glass)
        assertTrue(sun.any { it.emitPuddleSplash })
        assertTrue(storm.any { it.emitPuddleSplash })
        assertTrue(glass.any { it.emitPuddleSplash })

        val rubyAfter = RubyWeatherPlay.rainPuddleAftermathPlan(reduceMotion = false, batterySaver = false)
        assertTrue(rubyAfter.count { it.emitPuddleSplash } >= 2)
        assertTrue(rubyAfter.all { it.offsetXFraction in -RubyWeatherPlay.MAX_OFFSET_X_FRACTION..RubyWeatherPlay.MAX_OFFSET_X_FRACTION })
        assertTrue(rubyAfter.all { it.offsetYDp in -RubyWeatherPlay.MAX_HOP_UP_DP..0f })

        val reply = RubyChatEngine.reply("🌧️", RubyState(), RubyMood.CALM)
        assertEquals(RubyIntent.WEATHER, reply.intent)
        assertTrue(reply.text.contains("puddle", ignoreCase = true) || reply.text.contains("rain", ignoreCase = true))
    }
}
