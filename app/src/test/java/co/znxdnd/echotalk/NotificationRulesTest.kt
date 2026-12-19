package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.notifications.BannerThrottle
import co.znxdnd.echotalk.data.notifications.NotificationCategory
import co.znxdnd.echotalk.data.notifications.NotificationRules
import co.znxdnd.echotalk.data.notifications.SoundKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationRulesTest {

    @Test
    fun groupTitle_formatsProperly() {
        val singleMsg = NotificationRules.groupTitle(
            category = NotificationCategory.MESSAGE,
            actorName = "Sara",
            count = 1
        )
        assertEquals("New message from Sara", singleMsg)

        val multipleMsgs = NotificationRules.groupTitle(
            category = NotificationCategory.MESSAGE,
            actorName = "Sara",
            count = 3
        )
        assertEquals("3 messages from Sara", multipleMsgs)

        val blankName = NotificationRules.groupTitle(
            category = NotificationCategory.MESSAGE,
            actorName = "   ",
            count = 1
        )
        assertEquals("New message from Someone", blankName)
    }

    @Test
    fun relativeTime_formatsTimeWindows() {
        val now = 1_700_000_000_000L

        val justNow = NotificationRules.relativeTime(now, now - 30_000L)
        assertEquals("Just now", justNow)

        val fiveMin = NotificationRules.relativeTime(now, now - 5 * 60_000L)
        assertEquals("5 min ago", fiveMin)

        val threeHours = NotificationRules.relativeTime(now, now - 3 * 3_600_000L)
        assertEquals("3 h ago", threeHours)

        val yesterday = NotificationRules.relativeTime(now, now - 30 * 3_600_000L)
        assertEquals("Yesterday", yesterday)
    }

    @Test
    fun lockScreenText_handlesPreviewsFlag() {
        val title = "New message from Sara"
        val previewsOff = NotificationRules.lockScreenText(
            category = NotificationCategory.MESSAGE,
            previewsEnabled = false,
            title = title
        )
        assertEquals("New message", previewsOff)

        val previewsOn = NotificationRules.lockScreenText(
            category = NotificationCategory.MESSAGE,
            previewsEnabled = true,
            title = title
        )
        assertEquals(title, previewsOn)
    }

    @Test
    fun channelFor_mapsCategoriesToExpectedChannels() {
        assertEquals(
            "echotalk_messages_channel",
            NotificationRules.channelFor(NotificationCategory.MESSAGE)
        )
        assertEquals(
            "echotalk_calls_channel",
            NotificationRules.channelFor(NotificationCategory.CALL)
        )
        assertEquals(
            "echotalk_social_channel",
            NotificationRules.channelFor(NotificationCategory.FORUM)
        )
        assertEquals(
            "echotalk_verification_channel",
            NotificationRules.channelFor(NotificationCategory.VERIFICATION)
        )
    }

    @Test
    fun pushTypeFor_mapsOnlyPushEligibleCategories() {
        assertEquals("dm", NotificationRules.pushTypeFor(NotificationCategory.MESSAGE))
        assertEquals("incoming_call", NotificationRules.pushTypeFor(NotificationCategory.CALL))
        assertNull(NotificationRules.pushTypeFor(NotificationCategory.VERIFICATION))
    }

    @Test
    fun preferenceKeysFor_returnsCorrectPushKeys() {
        val callKeys = NotificationRules.preferenceKeysFor(NotificationCategory.CALL)
        assertEquals(listOf("notify_incoming_calls", "notify_missed_calls"), callKeys)

        val verificationKeys = NotificationRules.preferenceKeysFor(NotificationCategory.VERIFICATION)
        assertTrue(verificationKeys.isEmpty())
    }

    @Test
    fun soundFor_evaluatesQuietHoursAndProfiles() {
        val softSound = NotificationRules.soundFor(
            category = NotificationCategory.MESSAGE,
            profile = "soft",
            quietNow = false,
            focusActive = false,
            localSoundOn = true
        )
        assertEquals(SoundKind.SOFT, softSound)

        val forumSound = NotificationRules.soundFor(
            category = NotificationCategory.FORUM,
            profile = "soft",
            quietNow = false,
            focusActive = false,
            localSoundOn = true
        )
        assertEquals(SoundKind.NONE, forumSound)

        val messageInQuiet = NotificationRules.soundFor(
            category = NotificationCategory.MESSAGE,
            profile = "soft",
            quietNow = true,
            focusActive = false,
            localSoundOn = true
        )
        assertEquals(SoundKind.NONE, messageInQuiet)

        val callInQuiet = NotificationRules.soundFor(
            category = NotificationCategory.CALL,
            profile = "soft",
            quietNow = true,
            focusActive = false,
            localSoundOn = true
        )
        assertEquals(SoundKind.CALL, callInQuiet)
    }

    @Test
    fun bannerThrottle_throttlesRepeatedAndBurstBanners() {
        val throttle = BannerThrottle()
        var now = 1_000_000L

        // First message banner allowed
        assertTrue(throttle.allow(NotificationCategory.MESSAGE, "group1", now))
        throttle.record(NotificationCategory.MESSAGE, "group1", now)

        // Second banner 10s later is refused (global gap is 30s)
        now += 10_000L
        assertFalse(throttle.allow(NotificationCategory.MESSAGE, "group1", now))

        // Another conversation 40s after first (30s after the 10s attempt) is allowed
        now += 30_000L // 40s total from first
        assertTrue(throttle.allow(NotificationCategory.MESSAGE, "group2", now))
        throttle.record(NotificationCategory.MESSAGE, "group2", now)

        // Record up to 6 total in this hour
        val groups = listOf("g3", "g4", "g5", "g6")
        for (g in groups) {
            now += 35_000L
            assertTrue(throttle.allow(NotificationCategory.MESSAGE, g, now))
            throttle.record(NotificationCategory.MESSAGE, g, now)
        }

        // 7th banner within 1 hour is refused (max 6 per hour)
        now += 35_000L
        assertFalse(throttle.allow(NotificationCategory.MESSAGE, "g7", now))
    }

    @Test
    fun vibrationFor_respectsOffAndLongProfiles() {
        val offVibe = NotificationRules.vibrationFor(
            profile = "off",
            quietNow = false,
            focusActive = false
        )
        assertEquals(0, offVibe.pulseCount)

        val longVibe = NotificationRules.vibrationFor(
            profile = "long",
            quietNow = false,
            focusActive = false
        )
        assertEquals(2, longVibe.pulseCount)
    }
}
