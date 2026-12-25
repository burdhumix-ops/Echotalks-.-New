package co.znxdnd.echotalk

import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.data.notifications.NotificationChannels
import co.znxdnd.echotalk.data.notifications.NotificationRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = EchoTalkApplication::class)
class ChannelTest {

    @Test
    fun createsAllChannelsWithExpectedImportanceWithoutDeletingExistingChannels() {
        val context = ApplicationProvider.getApplicationContext<EchoTalkApplication>()
        NotificationChannels.createAll(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val expectedIds = listOf(
            NotificationRules.CHANNEL_MESSAGES,
            NotificationRules.CHANNEL_CALLS,
            NotificationRules.CHANNEL_ROOMS,
            NotificationRules.CHANNEL_VERIFICATION,
            NotificationRules.CHANNEL_SOCIAL,
            NotificationRules.CHANNEL_SYSTEM
        )
        expectedIds.forEach { channelId ->
            assertNotNull("Expected notification channel $channelId", manager.getNotificationChannel(channelId))
        }
        assertEquals(
            NotificationManager.IMPORTANCE_HIGH,
            manager.getNotificationChannel(NotificationRules.CHANNEL_CALLS).importance
        )
        assertEquals(
            NotificationManager.IMPORTANCE_LOW,
            manager.getNotificationChannel(NotificationRules.CHANNEL_SYSTEM).importance
        )

        val srcRoot = if (File("src/main/java").exists()) File("src/main/java") else File("app/src/main/java")
        srcRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                assertFalse(
                    "Found forbidden deleteNotificationChannel in ${file.name}",
                    file.readText().contains("deleteNotificationChannel")
                )
            }
    }
}
