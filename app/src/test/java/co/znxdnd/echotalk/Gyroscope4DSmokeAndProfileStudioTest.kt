package co.znxdnd.echotalk

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.screens.ProfileScreen
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import co.znxdnd.echotalk.ui.theme.Gyro4DSpecs
import co.znxdnd.echotalk.ui.theme.Gyroscope4DState
import co.znxdnd.echotalk.ui.theme.LiveThemePalettes
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.applyGyro4DDeadzone
import co.znxdnd.echotalk.ui.theme.echoAdaptiveGlassBorder
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import co.znxdnd.echotalk.ui.theme.echoScaffoldContainerColor
import co.znxdnd.echotalk.ui.theme.normalizeGyroAxis
import co.znxdnd.echotalk.ui.theme.smoothGyro4DStep
import co.znxdnd.echotalk.ui.theme.wrapAngleDiff
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Gyroscope4DSmokeAndProfileStudioTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun gyro4dMath_deadzoneNormalizationAngleWrapAndDampingStayBounded() {
        assertEquals(0f, applyGyro4DDeadzone(0.002f), 1e-6f)
        assertTrue(applyGyro4DDeadzone(0.05f) > 0f)

        val norm = normalizeGyroAxis(1.2f, maxRad = Gyro4DSpecs.MAX_TILT_RAD)
        assertEquals(1f, norm, 1e-5f)
        val normNeg = normalizeGyroAxis(-1.2f, maxRad = Gyro4DSpecs.MAX_TILT_RAD)
        assertEquals(-1f, normNeg, 1e-5f)

        val wrapped = wrapAngleDiff(-PI.toFloat() + 0.05f, PI.toFloat() - 0.05f)
        assertTrue("Shortest arc wrap must stay small: $wrapped", abs(wrapped) < 0.2f)

        val next = smoothGyro4DStep(
            current = Gyroscope4DState(tiltX = 0f, tiltY = 0f, depthZ = 0f, curlWarp = 0f, energy = 0.6f),
            targetTiltX = 0.8f,
            targetTiltY = -0.5f,
            targetDepthZ = 0.4f,
            angularImpulse = 1.5f
        )
        assertTrue(next.tiltX > 0f && next.tiltX < 0.8f)
        assertTrue(next.tiltY < 0f && next.tiltY > -0.5f)
        assertTrue(next.depthZ in -1f..1f)
        assertTrue(next.curlWarp in -1f..1f)
        assertTrue(next.energy in 0f..1f)

        // Faulty OEM sensor HAL inputs (NaN, +/-Infinity, zero/negative maxRad) must NEVER poison outputs
        listOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY).forEach { bad ->
            assertEquals("Deadzone must sanitize $bad", 0f, applyGyro4DDeadzone(bad), 1e-6f)
            assertEquals("Normalize must sanitize $bad", 0f, normalizeGyroAxis(bad, Gyro4DSpecs.MAX_TILT_RAD), 1e-6f)
            assertEquals("Wrap must sanitize current=$bad", 0f, wrapAngleDiff(bad, 0.3f), 1e-6f)
            assertEquals("Wrap must sanitize prev=$bad", 0f, wrapAngleDiff(0.3f, bad), 1e-6f)
            assertEquals("Bad maxRad=$bad must return 0", 0f, normalizeGyroAxis(0.4f, maxRad = bad), 1e-6f)
        }
        assertEquals("Zero maxRad must return 0", 0f, normalizeGyroAxis(0.4f, maxRad = 0f), 1e-6f)
        assertEquals("Negative maxRad must return 0", 0f, normalizeGyroAxis(0.4f, maxRad = -1f), 1e-6f)

        val poisoned = smoothGyro4DStep(
            current = Gyroscope4DState(
                tiltX = Float.NaN,
                tiltY = Float.POSITIVE_INFINITY,
                depthZ = Float.NEGATIVE_INFINITY,
                curlWarp = Float.NaN,
                energy = Float.POSITIVE_INFINITY
            ),
            targetTiltX = Float.NaN,
            targetTiltY = Float.NEGATIVE_INFINITY,
            targetDepthZ = Float.POSITIVE_INFINITY,
            angularImpulse = Float.NaN
        )
        assertGyroFiniteAndBounded(poisoned)

        // 1000-step rapid reversal + convergence + calm decay stress test
        var state = Gyroscope4DState()
        repeat(1000) { step ->
            val targetX = if (step < 500) (if (step % 2 == 0) 1.5f else -1.5f) else 0.7f
            val targetY = if (step < 500) (if (step % 3 == 0) -1.2f else 1.2f) else -0.4f
            val targetZ = if (step < 500) 0.9f else 0.2f
            val impulse = if (step < 500) 3.5f else 0f
            state = smoothGyro4DStep(state, targetX, targetY, targetZ, impulse)
            assertGyroFiniteAndBounded(state)
        }
        assertTrue("TiltX must converge toward 0.7f, got ${state.tiltX}", abs(state.tiltX - 0.7f) < 0.01f)
        assertTrue("TiltY must converge toward -0.4f, got ${state.tiltY}", abs(state.tiltY - (-0.4f)) < 0.01f)
        assertTrue("DepthZ must converge toward 0.2f, got ${state.depthZ}", abs(state.depthZ - 0.2f) < 0.01f)
        assertTrue("Energy must decay toward 0 when calm, got ${state.energy}", state.energy < 0.02f)
    }

    private fun assertGyroFiniteAndBounded(state: Gyroscope4DState) {
        assertTrue("tiltX must be finite: ${state.tiltX}", state.tiltX.isFinite() && state.tiltX in -1f..1f)
        assertTrue("tiltY must be finite: ${state.tiltY}", state.tiltY.isFinite() && state.tiltY in -1f..1f)
        assertTrue("depthZ must be finite: ${state.depthZ}", state.depthZ.isFinite() && state.depthZ in -1f..1f)
        assertTrue("curlWarp must be finite: ${state.curlWarp}", state.curlWarp.isFinite() && state.curlWarp in -1f..1f)
        assertTrue("energy must be finite: ${state.energy}", state.energy.isFinite() && state.energy in 0f..1f)
    }

    private fun compositeOver(foreground: Color, background: Color): Color {
        val a = foreground.alpha
        return Color(
            red = foreground.red * a + background.red * (1f - a),
            green = foreground.green * a + background.green * (1f - a),
            blue = foreground.blue * a + background.blue * (1f - a),
            alpha = 1f
        )
    }

    private fun wcagContrast(a: Color, b: Color): Float {
        val l1 = a.luminance()
        val l2 = b.luminance()
        return (max(l1, l2) + 0.05f) / (min(l1, l2) + 0.05f)
    }

    @Test
    fun iosSmokedGlassUi_activatesOnlyWhenSmokeThemeIsChosen() {
        val smokeThemes = setOf(
            AppTheme.EMBER_SMOKE,
            AppTheme.OCEAN_HAZE,
            AppTheme.VIOLET_DUSK,
            AppTheme.FOREST_MIST,
            AppTheme.ROSE_CLOUD
        )
        val livingAuroraGlassThemes = setOf(AppTheme.MINT_GLOW_LIVE, AppTheme.AURORA_PULSE)
        val artworkThemes = setOf(AppTheme.SPECIAL_AIKO, AppTheme.SPECIAL_WEB)
        val standardOpaqueThemes = AppTheme.entries.filter {
            it !in smokeThemes && it !in livingAuroraGlassThemes && it !in artworkThemes
        }
        val nonSmokeNonAuroraThemes = standardOpaqueThemes + artworkThemes

        // Explicitly assert complete partition of all 20 AppTheme enum entries
        assertEquals(20, AppTheme.entries.size)
        assertEquals(5, smokeThemes.size)
        assertEquals(2, livingAuroraGlassThemes.size)
        assertEquals(2, artworkThemes.size)
        assertEquals(11, standardOpaqueThemes.size)

        smokeThemes.forEach { t ->
            val custom = ThemeManager.getCustomColors(t)
            assertTrue("$t must set isLiveSmoke=true", custom.isLiveSmoke)
            assertTrue("$t must enable isGlassyAtmospheric=true", custom.isGlassyAtmospheric)
        }
        nonSmokeNonAuroraThemes.forEach { t ->
            val custom = ThemeManager.getCustomColors(t)
            assertFalse("$t must NOT enable isLiveSmoke", custom.isLiveSmoke)
            assertFalse("$t must NOT enable isGlassyAtmospheric", custom.isGlassyAtmospheric)
        }
        assertTrue(ThemeManager.getCustomColors(AppTheme.MINT_GLOW_LIVE).isMintGlowLive)
        assertTrue(ThemeManager.getCustomColors(AppTheme.AURORA_PULSE).isAuroraPulse)

        var activeTheme by mutableStateOf(AppTheme.BLACK)
        var capturedScaffoldColor: Color = Color.Unspecified
        var capturedGlassBorder: BorderStroke? = null
        var capturedSurfaceColor: Color = Color.Unspecified
        var expectedMaterialSurface: Color = Color.Unspecified

        composeRule.setContent {
            EchoTalkTheme(theme = activeTheme) {
                capturedScaffoldColor = echoScaffoldContainerColor()
                capturedGlassBorder = echoAdaptiveGlassBorder(AuroraGlassTint.CYAN)
                expectedMaterialSurface = MaterialTheme.colorScheme.surfaceContainerHigh
                capturedSurfaceColor = echoAdaptiveSurfaceColor(
                    AuroraGlassTint.CYAN,
                    expectedMaterialSurface
                )
            }
        }
        composeRule.waitForIdle()

        // Verify ALL 11 standard opaque themes stay completely opaque with NO smoked glass border
        standardOpaqueThemes.forEach { theme ->
            composeRule.runOnUiThread { activeTheme = theme }
            composeRule.waitForIdle()
            assertNull("$theme must NOT show iOS smoked glass border", capturedGlassBorder)
            assertFalse("$theme scaffold must remain opaque", capturedScaffoldColor == Color.Transparent)
            assertEquals("$theme card color must remain solid fallback", expectedMaterialSurface, capturedSurfaceColor)
        }

        // Verify artwork themes (SPECIAL_AIKO, SPECIAL_WEB) reveal artwork scaffold but NEVER enable iOS smoked glass border
        artworkThemes.forEach { theme ->
            composeRule.runOnUiThread { activeTheme = theme }
            composeRule.waitForIdle()
            assertNull("$theme artwork theme must NOT show iOS smoked glass border", capturedGlassBorder)
            assertEquals("$theme artwork theme scaffold reveals artwork", Color.Transparent, capturedScaffoldColor)
        }

        // Verify ALL 5 smoke themes enable transparent scaffold, specular border, and translucent glass
        smokeThemes.forEach { theme ->
            composeRule.runOnUiThread { activeTheme = theme }
            composeRule.waitForIdle()
            assertNotNull("$theme must enable iOS glass specular border", capturedGlassBorder)
            assertEquals("$theme scaffold must be Transparent so smoke shows through", Color.Transparent, capturedScaffoldColor)
            assertTrue("$theme card must be translucent smoked glass", capturedSurfaceColor.alpha < 0.75f)
        }

        // Rapid toggle sequence must leave ZERO stale glass state
        val toggleSequence = listOf(
            AppTheme.BLACK,
            AppTheme.EMBER_SMOKE,
            AppTheme.BLACK,
            AppTheme.OCEAN_HAZE,
            AppTheme.PINK_BLUSH,
            AppTheme.ROSE_CLOUD,
            AppTheme.OBSIDIAN,
            AppTheme.VIOLET_DUSK,
            AppTheme.CLASSIC
        )
        toggleSequence.forEach { theme ->
            composeRule.runOnUiThread { activeTheme = theme }
            composeRule.waitForIdle()
            val isSmoke = theme in smokeThemes
            if (isSmoke) {
                assertNotNull("Toggle -> $theme must turn glass border ON", capturedGlassBorder)
                assertEquals("Toggle -> $theme scaffold must be Transparent", Color.Transparent, capturedScaffoldColor)
                assertTrue("Toggle -> $theme surface must be translucent", capturedSurfaceColor.alpha < 0.75f)
            } else {
                assertNull("Toggle -> $theme must turn glass border OFF", capturedGlassBorder)
                assertFalse("Toggle -> $theme scaffold must be opaque", capturedScaffoldColor == Color.Transparent)
                assertEquals("Toggle -> $theme surface must be solid fallback", expectedMaterialSurface, capturedSurfaceColor)
            }
        }
    }

    @Test
    fun smokeThemeTranslucentSurfacesMaintainWcagBodyContrastOverBase() {
        LiveThemePalettes.all.forEach { palette ->
            val compositedSurface = compositeOver(
                foreground = palette.surface.copy(alpha = 0.64f),
                background = palette.base
            )
            val compositedVariant = compositeOver(
                foreground = palette.smoke1.copy(alpha = 0.56f),
                background = palette.base
            )
            val onSurfaceRatio = wcagContrast(palette.onSurface, compositedSurface)
            val onVariantRatio = wcagContrast(palette.onSurfaceVariant, compositedVariant)
            assertTrue(
                "${palette.name} onSurface contrast too low over composited glass: $onSurfaceRatio",
                onSurfaceRatio >= 4.5f
            )
            assertTrue(
                "${palette.name} onSurfaceVariant contrast too low over composited variant: $onVariantRatio",
                onVariantRatio >= 4.5f
            )
        }
    }

    @Test
    fun profileScreen_decluttersInlineThemesAndNavigatesCleanlyToEditStudioAndThemeStudio() {
        val repo = EchoTalkRepository.getInstance()
        val snapshot = repo.currentUser.value
        repo.setCurrentUser(
            User(
                id = "u-studio-test",
                name = "Aria",
                handle = "@aria",
                bio = "Dreaming in smoke glass",
                photos = listOf("https://example.com/p1.jpg", "https://example.com/p2.jpg")
            )
        )

        composeRule.setContent {
            EchoTalkTheme(theme = AppTheme.OCEAN_HAZE) {
                ProfileScreen(
                    repository = repo,
                    onOpenVault = {},
                    onOpenSoundscapes = {},
                    onTriggerBackdoor = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Connected Hub is shown and 20-theme list is NOT spammed inline on Profile
        composeRule.onNodeWithTag("profile_connected_hub").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_studio_item_EMBER_SMOKE").assertDoesNotExist()

        // Navigate into Edit Profile Studio -> edit Bio -> Photos & Grid -> Questions -> Sound & Privacy -> Done
        composeRule.onNodeWithTag("profile_hub_edit_studio").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edit_profile_studio_page").assertIsDisplayed()

        val updatedBio = "Smoked glass 4D preserved bio"
        composeRule.onNodeWithTag("studio_bio_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("studio_bio_input").performTextInput(updatedBio)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("edit_studio_tab_photos").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_grid_photo_0").assertIsDisplayed()

        composeRule.onNodeWithTag("edit_studio_tab_questions").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("edit_studio_tab_vibe").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_tab_visibility_btn").performScrollTo().assertIsDisplayed()

        // Tapping Done from VIBE_PRIVACY tab MUST persist pending Identity/Bio edits
        composeRule.onNodeWithTag("edit_studio_done_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_connected_hub").assertIsDisplayed()
        assertEquals(
            "Done from non-identity tab must save pending bio edit instead of silently discarding it",
            updatedBio,
            repo.currentUser.value.bio
        )

        // Navigate to Theme Studio & switch smoke theme -> return cleanly
        composeRule.onNodeWithTag("profile_hub_theme_studio").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("theme_studio_page").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_studio_filter_LIVE_SMOKE_4D").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("theme_studio_list")
            .performScrollToNode(hasTestTag("theme_studio_item_EMBER_SMOKE"))
        composeRule.onNodeWithTag("theme_studio_item_EMBER_SMOKE").performClick()
        composeRule.waitForIdle()
        assertEquals(AppTheme.EMBER_SMOKE, repo.theme.value)

        composeRule.onNodeWithTag("theme_studio_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_connected_hub").assertIsDisplayed()

        repo.setCurrentUser(snapshot)
    }
}
