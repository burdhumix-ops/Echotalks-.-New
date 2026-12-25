package co.znxdnd.echotalk

import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.core.network.ConnectivityWatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = EchoTalkApplication::class)
class NoPollingLoopTest {

    @Test
    fun connectivityWatcherDrivesReconnectOnlyOnOfflineToOnlineTransition() {
        val context = ApplicationProvider.getApplicationContext<EchoTalkApplication>()
        val watcher = ConnectivityWatcher.getInstance(context)
        var reconnectEvents = 0
        val listener: () -> Unit = { reconnectEvents++ }
        watcher.addOnReconnectListener(listener)

        try {
            watcher.updateOnlineState(false)
            assertFalse(watcher.isOnline.value)
            assertEquals(0, reconnectEvents)

            // Repeated offline transitions do not poll or fire reconnects
            watcher.updateOnlineState(false)
            assertEquals(0, reconnectEvents)

            // Returning online triggers event-driven reconnect hook once
            watcher.updateOnlineState(true)
            assertTrue(watcher.isOnline.value)
            assertEquals(1, reconnectEvents)

            // Staying online does not spuriously re-trigger
            watcher.updateOnlineState(true)
            assertEquals(1, reconnectEvents)
        } finally {
            watcher.removeOnReconnectListener(listener)
            watcher.updateOnlineState(true)
        }
    }
}
