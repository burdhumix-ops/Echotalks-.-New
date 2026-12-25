package co.znxdnd.echotalk

import co.znxdnd.echotalk.weather.WeatherKind
import co.znxdnd.echotalk.weather.WeatherTriggers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeatherTriggerTest {
    @Test
    fun detectsAllFiveWeatherEmojisWithAndWithoutVariationSelector() {
        assertEquals(WeatherKind.SNOW, WeatherTriggers.primaryKind("\u2744\uFE0F hi"))
        assertEquals(WeatherKind.SNOW, WeatherTriggers.primaryKind("hi \u2744 there"))
        assertEquals(WeatherKind.SNOW, WeatherTriggers.primaryKind("cold \u2744"))
        assertEquals(WeatherKind.AUTUMN, WeatherTriggers.primaryKind("\uD83C\uDF41"))
        assertEquals(WeatherKind.RAIN, WeatherTriggers.primaryKind("wet \uD83C\uDF27\uFE0F"))
        assertEquals(WeatherKind.RAIN, WeatherTriggers.primaryKind("wet \uD83C\uDF27"))
        assertEquals(WeatherKind.SPRING, WeatherTriggers.primaryKind("\uD83C\uDF3C bloom"))
        assertEquals(WeatherKind.SUMMER, WeatherTriggers.primaryKind("bright \uD83C\uDF1E"))
    }

    @Test
    fun firstEmojiWinsAndNonWeatherTextReturnsNull() {
        assertEquals(WeatherKind.RAIN, WeatherTriggers.primaryKind("later \uD83C\uDF27 then \u2744\uFE0F"))
        assertEquals(WeatherKind.AUTUMN, WeatherTriggers.primaryKind("\uD83C\uDF41 and \uD83C\uDF1E"))
        assertNull(WeatherTriggers.primaryKind("just chatting"))
    }
}
