package co.znxdnd.echotalk.data.theme

import java.util.Locale

object ThemeScheduleRules {
    const val MINUTES_IN_DAY = 24 * 60

    fun toMinutes(hour: Int, minute: Int): Int {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        return h * 60 + m
    }

    fun isDarkAt(nowMinutes: Int, darkStartMinutes: Int, lightStartMinutes: Int): Boolean {
        val now = ((nowMinutes % MINUTES_IN_DAY) + MINUTES_IN_DAY) % MINUTES_IN_DAY
        val dark = ((darkStartMinutes % MINUTES_IN_DAY) + MINUTES_IN_DAY) % MINUTES_IN_DAY
        val light = ((lightStartMinutes % MINUTES_IN_DAY) + MINUTES_IN_DAY) % MINUTES_IN_DAY
        if (dark == light) return false
        return if (dark < light) {
            now in dark until light
        } else {
            now >= dark || now < light
        }
    }

    fun formatMinutes(minutes: Int): String {
        val clamped = ((minutes % MINUTES_IN_DAY) + MINUTES_IN_DAY) % MINUTES_IN_DAY
        val hour24 = clamped / 60
        val min = clamped % 60
        val amPm = if (hour24 < 12) "AM" else "PM"
        val hour12 = when (val h = hour24 % 12) {
            0 -> 12
            else -> h
        }
        return String.format(Locale.US, "%d:%02d %s", hour12, min, amPm)
    }
}
