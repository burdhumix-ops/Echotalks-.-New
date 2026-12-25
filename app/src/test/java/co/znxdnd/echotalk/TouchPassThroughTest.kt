package co.znxdnd.echotalk

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import co.znxdnd.echotalk.weather.DeviceTier
import co.znxdnd.echotalk.weather.EffectIntensity
import co.znxdnd.echotalk.weather.WeatherKind
import co.znxdnd.echotalk.weather.WeatherOverlay
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TouchPassThroughTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun messageButtonStillReceivesTapEvenWhenWeatherOverlayIsPresent() {
        var tapped = false
        rule.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize()) {
                    WeatherOverlay(
                        kind = WeatherKind.SNOW,
                        intensity = EffectIntensity.NORMAL,
                        reduceMotion = true,
                        batterySaver = false,
                        tier = DeviceTier.MID
                    )
                    Button(
                        onClick = { tapped = true },
                        modifier = Modifier.testTag("message_under_weather")
                    ) {
                        Text("Message")
                    }
                }
            }
        }
        rule.onNodeWithTag("message_under_weather").performClick()
        assertTrue(tapped)
    }
}
