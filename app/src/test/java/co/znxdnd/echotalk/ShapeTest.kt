package co.znxdnd.echotalk

import co.znxdnd.echotalk.weather.ShapeCache
import co.znxdnd.echotalk.weather.WeatherKind
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ShapeTest {
    @Test
    fun shapesAreNonEmptyAndBuiltOnce() {
        val leaf1 = ShapeCache.get(WeatherKind.AUTUMN)
        val leaf2 = ShapeCache.get(WeatherKind.AUTUMN)
        val petal1 = ShapeCache.get(WeatherKind.SPRING)
        val petal2 = ShapeCache.get(WeatherKind.SPRING)
        assertFalse(leaf1.isEmpty)
        assertFalse(petal1.isEmpty)
        assertSame(leaf1, leaf2)
        assertSame(petal1, petal2)
    }
}
