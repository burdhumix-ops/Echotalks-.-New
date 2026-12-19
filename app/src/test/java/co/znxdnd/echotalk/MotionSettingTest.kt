package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.theme.SpecialMotionMode
import co.znxdnd.echotalk.ui.theme.SpecialThemeMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionSettingTest {

    @Test
    fun defaultModeIsWideAndBreathingEnabled() {
        assertEquals(SpecialMotionMode.WIDE, SpecialMotionMode.fromId(null))
        assertEquals(SpecialMotionMode.WIDE, SpecialMotionMode.fromId("unknown"))
        assertEquals(SpecialMotionMode.CALM, SpecialMotionMode.fromId("calm"))
        assertEquals(SpecialMotionMode.OFF, SpecialMotionMode.fromId("off"))
    }

    @Test
    fun offDisablesSensorAndBreathing() {
        assertFalse(SpecialThemeMotion.shouldListenToSensor(SpecialMotionMode.OFF, reduceMotion = false, batterySaver = false))
        assertFalse(SpecialThemeMotion.shouldBreathe(SpecialMotionMode.OFF, breathingEnabled = true, reduceMotion = false, batterySaver = false))
    }

    @Test
    fun calmListensToSensorWithoutBreathing() {
        assertTrue(SpecialThemeMotion.shouldListenToSensor(SpecialMotionMode.CALM, reduceMotion = false, batterySaver = false))
        assertFalse(SpecialThemeMotion.shouldBreathe(SpecialMotionMode.CALM, breathingEnabled = true, reduceMotion = false, batterySaver = false))
    }

    @Test
    fun wideRespectsReduceMotionAndBatterySaver() {
        assertTrue(SpecialThemeMotion.shouldBreathe(SpecialMotionMode.WIDE, breathingEnabled = true, reduceMotion = false, batterySaver = false))
        assertFalse(SpecialThemeMotion.shouldBreathe(SpecialMotionMode.WIDE, breathingEnabled = false, reduceMotion = false, batterySaver = false))
        assertFalse(SpecialThemeMotion.shouldBreathe(SpecialMotionMode.WIDE, breathingEnabled = true, reduceMotion = true, batterySaver = false))
        assertFalse(SpecialThemeMotion.shouldListenToSensor(SpecialMotionMode.WIDE, reduceMotion = false, batterySaver = true))
    }

    @Test
    fun legacyTiltFalseMapsToOff() {
        assertEquals(SpecialMotionMode.OFF, SpecialThemeMotion.modeFromLegacyTilt(false))
        assertEquals(SpecialMotionMode.WIDE, SpecialThemeMotion.modeFromLegacyTilt(true))
    }
}
