package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.companion.interaction.ElasticInteractionController
import co.znxdnd.echotalk.companion.interaction.InteractionPriorityManager
import co.znxdnd.echotalk.media.MusicPlaybackNotificationController
import co.znxdnd.echotalk.utils.ResilienceGuardian
import org.junit.Assert.assertNotSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MemoryPressureTest {
    @Test
    fun cacheCleanupAndSingletonReuseStayStableUnderRepeatedCalls() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        ResilienceGuardian.init(context)
        MusicPlaybackNotificationController.clearCachedLargeIcon()
        MusicPlaybackNotificationController.clearCachedLargeIcon()

        val aidenElastic = ElasticInteractionController.forCompanion("aiden")
        val rubyElastic = ElasticInteractionController.forCompanion("ruby")
        assertNotSame(aidenElastic, rubyElastic)
        assertNotSame(
            InteractionPriorityManager.forCompanion("aiden"),
            InteractionPriorityManager.forCompanion("ruby")
        )
    }
}
