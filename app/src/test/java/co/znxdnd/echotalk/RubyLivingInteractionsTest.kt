package co.znxdnd.echotalk

import android.content.Context
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.companion.ruby.RubyAnimState
import co.znxdnd.echotalk.companion.ruby.RubyCharacterFrame
import co.znxdnd.echotalk.companion.ruby.RubyCompanionEvent
import co.znxdnd.echotalk.companion.ruby.RubyFacialState
import co.znxdnd.echotalk.companion.ruby.RubyLivingMoodRules
import co.znxdnd.echotalk.companion.ruby.RubyMouthShape
import co.znxdnd.echotalk.companion.ruby.RubySpec
import co.znxdnd.echotalk.companion.ruby.RubySpriteView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RubyLivingInteractionsTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun crownPatZoneMatchesTopHairAndExcludesFaceAndBoots() {
        assertTrue(RubyLivingMoodRules.isCrownPatZone(0.42f, 0.12f))
        assertTrue(RubyLivingMoodRules.isCrownPatZone(0.24f, 0.16f))
        assertTrue(RubyLivingMoodRules.isCrownPatZone(0.62f, 0.10f))

        assertFalse("Eyes must not count as head pat", RubyLivingMoodRules.isCrownPatZone(0.30f, 0.42f))
        assertFalse("Mouth must not count as head pat", RubyLivingMoodRules.isCrownPatZone(0.38f, 0.53f))
        assertFalse("Boots must not count as head pat", RubyLivingMoodRules.isCrownPatZone(0.45f, 0.94f))
        assertFalse("Far-left ear tip is outside crown pat zone", RubyLivingMoodRules.isCrownPatZone(0.04f, 0.28f))
    }

    @Test
    fun ambientMoodRulesMapMusicTalkingAndSleepyHoursCorrectly() {
        // Talking always takes priority
        assertEquals(
            "Talk",
            RubyLivingMoodRules.resolveAmbientBodyAction("Dance", isMusicPlaying = true, isTalking = true, hourOfDay = 2)
        )
        assertEquals(
            RubyCompanionEvent.TALKING_PULSE,
            RubyLivingMoodRules.resolveAmbientEvent(isMusicPlaying = true, isTalking = true, hourOfDay = 2)
        )

        // Explicit wave / hop stays honored when not talking
        assertEquals(
            "Wave",
            RubyLivingMoodRules.resolveAmbientBodyAction("Wave", isMusicPlaying = true, isTalking = false, hourOfDay = 14)
        )

        // Music playback triggers joyful dance when idle
        assertEquals(
            "Dance",
            RubyLivingMoodRules.resolveAmbientBodyAction("Idle", isMusicPlaying = true, isTalking = false, hourOfDay = 14)
        )
        assertEquals(
            RubyCompanionEvent.HAPPY_REACTION,
            RubyLivingMoodRules.resolveAmbientEvent(isMusicPlaying = true, isTalking = false, hourOfDay = 14)
        )

        // Late night (23..5) settles into cozy sleepy idle
        assertEquals(
            "Sleep",
            RubyLivingMoodRules.resolveAmbientBodyAction("Idle", isMusicPlaying = false, isTalking = false, hourOfDay = 23)
        )
        assertEquals(
            RubyCompanionEvent.SLEEPY_REST,
            RubyLivingMoodRules.resolveAmbientEvent(isMusicPlaying = false, isTalking = false, hourOfDay = 2)
        )

        // Daytime idle remains crisp Idle
        assertEquals(
            "Idle",
            RubyLivingMoodRules.resolveAmbientBodyAction("Idle", isMusicPlaying = false, isTalking = false, hourOfDay = 10)
        )
        assertEquals(
            RubyCompanionEvent.IDLE,
            RubyLivingMoodRules.resolveAmbientEvent(isMusicPlaying = false, isTalking = false, hourOfDay = 10)
        )
    }

    @Test
    fun contactShadowShrinksAndFadesDuringHop() {
        val groundedScale = RubyLivingMoodRules.computeContactShadowScale(hopOffsetPx = 0f, rootOffsetY = 0f)
        val peakScale = RubyLivingMoodRules.computeContactShadowScale(hopOffsetPx = -18f, rootOffsetY = 0.25f)
        val groundedAlpha = RubyLivingMoodRules.computeContactShadowAlpha(hopOffsetPx = 0f, rootOffsetY = 0f)
        val peakAlpha = RubyLivingMoodRules.computeContactShadowAlpha(hopOffsetPx = -18f, rootOffsetY = 0.25f)

        assertEquals(1.0f, groundedScale, 0.001f)
        assertTrue("Shadow must shrink on jump", peakScale < groundedScale && peakScale >= 0.62f)
        assertTrue("Shadow must soften on jump", peakAlpha < groundedAlpha && peakAlpha >= 0.08f)
    }

    @Test
    fun talkingMouthAndGazeOverlaysAppearOnlyWhenActive() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val resId = ctx.resources.getIdentifier(RubySpec.CUTOUT_DRAWABLE_NAME, "drawable", ctx.packageName)
        assertTrue(resId != 0)

        rule.setContent {
            MaterialTheme {
                RubySpriteView(
                    cutoutResId = resId,
                    frame = RubyCharacterFrame(
                        state = RubyAnimState.TALKING,
                        face = RubyFacialState(
                            blinkClosure = 0f,
                            blushIntensity = 0f,
                            mouthShape = RubyMouthShape.TALKING,
                            mouthOpenAmount = 0.72f
                        )
                    ),
                    gazeX = 0.5f,
                    gazeY = -0.3f,
                    gazeStrength = 0.85f,
                    reducedMotion = false,
                    modifier = Modifier.size(180.dp)
                )
            }
        }
        rule.onNodeWithTag("ruby_contact_shadow").assertIsDisplayed()
        rule.onNodeWithTag("ruby_sprite_mouth_overlay").assertIsDisplayed()
        rule.onNodeWithTag("ruby_sprite_gaze_overlay").assertIsDisplayed()
        rule.onNodeWithTag("ruby_sprite_blink_overlay").assertDoesNotExist()
    }

    @Test
    fun reducedMotionKeepsAllOverlaysAndShadowHiddenForExactRestIdentity() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val resId = ctx.resources.getIdentifier(RubySpec.CUTOUT_DRAWABLE_NAME, "drawable", ctx.packageName)
        assertTrue(resId != 0)

        rule.setContent {
            MaterialTheme {
                RubySpriteView(
                    cutoutResId = resId,
                    frame = RubyCharacterFrame(
                        state = RubyAnimState.TALKING,
                        face = RubyFacialState(
                            blinkClosure = 1f,
                            blushIntensity = 0.8f,
                            mouthShape = RubyMouthShape.TALKING,
                            mouthOpenAmount = 0.9f
                        )
                    ),
                    gazeStrength = 1f,
                    reducedMotion = true,
                    modifier = Modifier.size(180.dp)
                )
            }
        }
        rule.onNodeWithTag("ruby_sprite_image").assertIsDisplayed()
        rule.onNodeWithTag("ruby_contact_shadow").assertDoesNotExist()
        rule.onNodeWithTag("ruby_sprite_mouth_overlay").assertDoesNotExist()
        rule.onNodeWithTag("ruby_sprite_gaze_overlay").assertDoesNotExist()
        rule.onNodeWithTag("ruby_sprite_blink_overlay").assertDoesNotExist()
        rule.onNodeWithTag("ruby_sprite_blush_overlay").assertDoesNotExist()
    }
}
