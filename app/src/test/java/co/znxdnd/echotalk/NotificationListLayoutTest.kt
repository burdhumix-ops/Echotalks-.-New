package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class NotificationListLayoutTest {
    @Test
    fun notificationListGroupsTodayAndEarlierWithStickyHeadersAndSwipeDismiss() {
        val center = (File("src/main/java/co/znxdnd/echotalk/ui/screens/notifications/NotificationCenterScreen.kt")
            .takeIf { it.exists() } ?: File("app/src/main/java/co/znxdnd/echotalk/ui/screens/notifications/NotificationCenterScreen.kt"))
            .readText()
        assertTrue(center.contains("\"Today\""))
        assertTrue(center.contains("\"Earlier\""))
        assertTrue(center.contains("SwipeToDismissBox"))

        val part2 = (File("src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2MusicDiscoverNotif.kt")
            .takeIf { it.exists() } ?: File("app/src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2MusicDiscoverNotif.kt"))
            .readText()
        assertTrue(part2.contains("stickyHeader"))
        assertTrue(part2.contains("SwipeToDismissBox"))
        assertTrue(part2.contains("if (item.unread)"))
    }
}
