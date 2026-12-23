package co.znxdnd.echotalk

import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.data.notifications.NotificationChannels
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.fcm.EchoTalkFirebaseMessagingService
import co.znxdnd.echotalk.fcm.FcmNotificationManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FcmPushNotificationTest {

    private lateinit var context: Context
    private lateinit var notificationManager: NotificationManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        EchoTalkRepository.getInstance()
        NotificationChannels.createAll(context)
    }

    @Test
    fun liveAudioRoomsNotificationChannel_isRegisteredWithHighImportance() {
        val channel = notificationManager.getNotificationChannel(EchoTalkFirebaseMessagingService.CHANNEL_ROOMS_ID)
        assertNotNull("Rooms channel must exist in NotificationManager", channel)
        assertEquals("EchoTalks Live Audio Rooms", channel.name.toString())
        assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.importance)
    }

    @Test
    fun directMessageNotification_postsNotificationWithCorrectExtrasAndChannel() {
        val shadowManager = Shadows.shadowOf(notificationManager)
        val initialCount = shadowManager.allNotifications.size

        FcmNotificationManager.simulateIncomingDirectMessage(
            context = context,
            senderName = "Grace",
            message = "Hey, are you free for a call?",
            senderId = "u-grace-42"
        )

        val notifications = shadowManager.allNotifications
        assertTrue("Notification count should increase", notifications.size > initialCount)

        val lastNotification = notifications.last()
        assertEquals(EchoTalkFirebaseMessagingService.CHANNEL_ID, lastNotification.channelId)

        val title = lastNotification.extras.getString("android.title")
        val text = lastNotification.extras.getCharSequence("android.text")?.toString()
        assertTrue("Title should mention sender", title?.contains("Grace") == true)
        assertEquals("Hey, are you free for a call?", text)
    }

    @Test
    fun liveAudioRoomInvite_postsNotificationWithJoinActionAndRoomId() {
        val shadowManager = Shadows.shadowOf(notificationManager)
        val initialCount = shadowManager.allNotifications.size

        FcmNotificationManager.simulateIncomingRoomInvite(
            context = context,
            senderName = "Leo",
            roomTitle = "Indie Game Dev Lounge",
            roomId = "room-dev-101",
            senderId = "u-leo-88"
        )

        val notifications = shadowManager.allNotifications
        assertTrue("Room notification count should increase", notifications.size > initialCount)

        val lastNotification = notifications.last()
        assertEquals(EchoTalkFirebaseMessagingService.CHANNEL_ROOMS_ID, lastNotification.channelId)

        val title = lastNotification.extras.getString("android.title")
        val text = lastNotification.extras.getCharSequence("android.text")?.toString()
        assertTrue("Title should mention room or sender", title?.contains("Leo") == true)
        assertTrue("Text should include room title", text?.contains("Indie Game Dev Lounge") == true)

        // Verify action contains "Join Room"
        val hasJoinAction = lastNotification.actions?.any { action ->
            action.title?.toString()?.contains("Join Room", ignoreCase = true) == true
        } ?: false
        assertTrue("Notification must have 'Join Room' action button", hasJoinAction)
    }

    @Test
    fun liveAudioRoomInvite_suppressedWhenRoomInvitationsDisabled() {
        val repo = EchoTalkRepository.getInstance()
        repo.updateAllowRoomInvitations(false)

        val shadowManager = Shadows.shadowOf(notificationManager)
        val initialCount = shadowManager.allNotifications.size

        FcmNotificationManager.simulateIncomingRoomInvite(
            context = context,
            senderName = "Alex",
            roomTitle = "Secret Jam",
            roomId = "room-secret-999"
        )

        val notifications = shadowManager.allNotifications
        assertEquals("Notification should be suppressed when allowRoomInvitations is false", initialCount, notifications.size)

        // Reset
        repo.updateAllowRoomInvitations(true)
    }

    @Test
    fun roomInviteAliasesAndChessChallenge_classifyProperly() {
        assertEquals(
            co.znxdnd.echotalk.data.experience.NotificationCategory.ROOM_INVITE,
            co.znxdnd.echotalk.fcm.NotificationRelevanceManager.classifyType("live_audio_invite", "r1")
        )
        assertEquals(
            co.znxdnd.echotalk.data.experience.NotificationCategory.ROOM_INVITE,
            co.znxdnd.echotalk.fcm.NotificationRelevanceManager.classifyType("live_room_invite", "r1")
        )
        assertEquals(
            co.znxdnd.echotalk.data.experience.NotificationCategory.ROOM_INVITE,
            co.znxdnd.echotalk.fcm.NotificationRelevanceManager.classifyType("audio_room_invite", "r1")
        )
        assertEquals(
            co.znxdnd.echotalk.data.experience.NotificationCategory.CONNECTION_REQUEST,
            co.znxdnd.echotalk.fcm.NotificationRelevanceManager.classifyType("chess_challenge", null)
        )
    }

    @Test
    fun stableNotificationId_isDeterministicAndPositive() {
        val idA = EchoTalkFirebaseMessagingService.stableNotificationId("dm_user_1")
        val idA2 = EchoTalkFirebaseMessagingService.stableNotificationId("dm_user_1")
        val idB = EchoTalkFirebaseMessagingService.stableNotificationId("dm_user_2")
        assertEquals(idA, idA2)
        assertTrue(idA > 0)
        assertTrue(idA != idB)
    }
}
