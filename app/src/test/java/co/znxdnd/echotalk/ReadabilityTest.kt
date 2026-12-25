package co.znxdnd.echotalk

import androidx.compose.material3.lightColorScheme
import co.znxdnd.echotalk.weather.WeatherKind
import co.znxdnd.echotalk.weather.weatherPalette
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadabilityTest {
    @Test
    fun weatherColorsStayTranslucentSoBubblesRemainReadable() {
        val palette = weatherPalette(lightColorScheme())
        WeatherKind.entries.forEach { kind ->
            palette.getValue(kind).forEach { color ->
                assertTrue("Color alpha for $kind must be < 0.95f", color.alpha < 0.95f)
            }
        }
    }
}
