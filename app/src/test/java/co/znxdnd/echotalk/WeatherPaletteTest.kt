package co.znxdnd.echotalk

import androidx.compose.material3.lightColorScheme
import co.znxdnd.echotalk.weather.WeatherKind
import co.znxdnd.echotalk.weather.weatherPalette
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherPaletteTest {
    @Test
    fun everyWeatherKindHasNonOpaqueThemeDerivedColors() {
        val palette = weatherPalette(lightColorScheme())
        WeatherKind.entries.forEach { kind ->
            val colors = palette[kind].orEmpty()
            assertTrue("Expected color for $kind", colors.isNotEmpty())
            assertTrue("Expected translucent colors for $kind", colors.all { it.alpha < 1f })
        }
    }
}
