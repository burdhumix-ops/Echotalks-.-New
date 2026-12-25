package co.znxdnd.echotalk

import android.content.Intent
import co.znxdnd.echotalk.core.navigation.DeepLinkDestination
import co.znxdnd.echotalk.core.navigation.NotificationDeepLinkRouter
import co.znxdnd.echotalk.data.notifications.NotificationRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = EchoTalkApplication::class)
class NotificationDeepLinkTest {

    @Test
    fun parsesDmFriendRoomProfileCallExtrasAndClearsConsumedExtras() {
        val intent = Intent().apply {
            putExtra(NotificationDeepLinkRouter.EXTRA_ACTIVE_PARTNER_ID, "p_1")
            putExtra(NotificationDeepLinkRouter.EXTRA_ROOM_ID, "room_general")
            putExtra(NotificationDeepLinkRouter.EXTRA_PROFILE_USER_ID, "u_99")
            putExtra(NotificationDeepLinkRouter.EXTRA_FRIEND_REQUEST_USER_ID, "u_req")
            putExtra(NotificationDeepLinkRouter.EXTRA_OPEN_NOTIFICATION_CENTER, true)
        }

        val destinations = NotificationDeepLinkRouter.parseIntent(intent, clearConsumedExtras = true)
        assertTrue(destinations.contains(DeepLinkDestination.DirectMessage("p_1")))
        assertTrue(destinations.contains(DeepLinkDestination.LiveRoom("room_general")))
        assertTrue(destinations.contains(DeepLinkDestination.UserProfile("u_99")))
        assertTrue(destinations.contains(DeepLinkDestination.FriendRequest("u_req")))
        assertTrue(destinations.contains(DeepLinkDestination.NotificationCenter))

        // Consumed extras must be cleared so orientation change does not replay
        assertFalse(intent.hasExtra(NotificationDeepLinkRouter.EXTRA_ACTIVE_PARTNER_ID))
        assertFalse(intent.hasExtra(NotificationDeepLinkRouter.EXTRA_ROOM_ID))
        assertFalse(intent.hasExtra(NotificationDeepLinkRouter.EXTRA_PROFILE_USER_ID))
    }

    @Test
    fun notificationRowsMapEveryCategoryToExplicitDestination() {
        val dmRow = NotificationRow(id = "n1", category = "message", actorId = "p_10")
        assertEquals(DeepLinkDestination.DirectMessage("p_10"), NotificationDeepLinkRouter.fromNotificationRow(dmRow))

        val reqRow = NotificationRow(id = "n2", category = "friend_request", actorId = "u_5")
        assertEquals(DeepLinkDestination.FriendRequest("u_5"), NotificationDeepLinkRouter.fromNotificationRow(reqRow))

        val roomRow = NotificationRow(id = "n3", category = "room", targetId = "room_vip")
        assertEquals(DeepLinkDestination.LiveRoom("room_vip"), NotificationDeepLinkRouter.fromNotificationRow(roomRow))

        val verifRow = NotificationRow(id = "n4", category = "verification")
        assertEquals(DeepLinkDestination.Verification, NotificationDeepLinkRouter.fromNotificationRow(verifRow))

        val communityRow = NotificationRow(id = "n5", category = "community", targetId = "comm_2")
        assertEquals(DeepLinkDestination.Community("comm_2"), NotificationDeepLinkRouter.fromNotificationRow(communityRow))
    }
}
