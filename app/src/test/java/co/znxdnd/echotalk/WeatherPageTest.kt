package co.znxdnd.echotalk

import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.weather.DiscardWeatherChangesDialog
import co.znxdnd.echotalk.weather.EffectIntensity
import co.znxdnd.echotalk.weather.WeatherEditorState
import co.znxdnd.echotalk.weather.WeatherKind
import co.znxdnd.echotalk.weather.WeatherPrefs
import co.znxdnd.echotalk.weather.WeatherSettingsContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class WeatherPageTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun rendersPreviewIntensityAndAllWeatherAndBehaviorSwitches() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        Settings.Global.putFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        var latest = WeatherPrefs()
        var resetClicks = 0
        var applyClicks = 0
        rule.setContent {
            MaterialTheme {
                WeatherSettingsContent(
                    prefs = latest,
                    onPrefsChange = { latest = it },
                    onResetDraft = { resetClicks++ },
                    onApply = { applyClicks++ }
                )
            }
        }

        rule.onNodeWithTag("weather_preview_card").assertIsDisplayed().assertHeightIsEqualTo(160.dp)
        rule.onNodeWithTag("weather_test_button").assertIsDisplayed().performClick()
        rule.onNodeWithTag("weather_testing_chip").assertIsDisplayed()
        rule.onNodeWithTag("weather_intensity_normal")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Selected"))
        rule.onNodeWithTag("weather_intensity_high")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Not selected"))
            .assertIsDisplayed()
            .performClick()
        assertEquals(EffectIntensity.HIGH, latest.intensityValue())

        WeatherKind.entries.forEach { kind ->
            val tag = "weather_switch_${kind.name.lowercase()}"
            rule.onNodeWithTag("weather_settings_list").performScrollToNode(hasTestTag(tag))
            rule.onNodeWithTag(tag).assertIsDisplayed()
        }

        rule.onNodeWithTag("weather_settings_list")
            .performScrollToNode(hasTestTag("weather_switch_rain"))
        rule.onNodeWithTag("weather_switch_rain").performClick()
        assertFalse(WeatherKind.RAIN in latest.enabledKinds())

        rule.onNodeWithTag("weather_settings_list")
            .performScrollToNode(hasTestTag("weather_aiden_reacts_switch"))
        rule.onNodeWithTag("weather_aiden_reacts_switch").performClick()
        assertFalse(latest.companionReacts)

        rule.onNodeWithTag("weather_settings_list")
            .performScrollToNode(hasTestTag("weather_pause_battery_saver_switch"))
        rule.onNodeWithTag("weather_pause_battery_saver_switch").performClick()
        assertFalse(latest.pauseInBatterySaver)

        rule.onNodeWithTag("weather_editor_reset_button").assertIsDisplayed().performClick()
        rule.onNodeWithTag("weather_editor_apply_button").assertIsDisplayed().performClick()
        assertEquals(1, resetClicks)
        assertEquals(1, applyClicks)
    }

    @Test
    fun editorStateTracksDirtyFlagAndDiscardDialogActionsWork() {
        val base = WeatherPrefs()
        val clean = WeatherEditorState(saved = base, draft = base)
        assertFalse(clean.isDirty)
        val dirty = clean.withDraft(base.withIntensity(EffectIntensity.LOW))
        assertTrue(dirty.isDirty)
        assertFalse(dirty.applied().isDirty)

        var discarded = false
        var kept = false
        rule.setContent {
            MaterialTheme {
                DiscardWeatherChangesDialog(
                    onDiscard = { discarded = true },
                    onKeepEditing = { kept = true }
                )
            }
        }

        rule.onNodeWithTag("weather_discard_confirm").performClick()
        rule.onNodeWithTag("weather_keep_editing").performClick()
        assertTrue(discarded)
        assertTrue(kept)
    }
}
