package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.remote.RealtimeSubscriptionGuard
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Acceptance test for G1:
 * Ensures singleton realtime streams (presence, profiles, friendships) and scoped streams
 * (room, DM conversation) never open duplicate channels when already active for the same target.
 */
class RealtimeSingletonTest {

    @Test
    fun singletonStreamStartsOnlyWhenInactive() {
        assertTrue(RealtimeSubscriptionGuard.shouldStartSingleton(isJobActive = false))
        assertFalse(RealtimeSubscriptionGuard.shouldStartSingleton(isJobActive = true))
    }

    @Test
    fun scopedStreamSkipsDuplicateSubscribeForSameActiveTarget() {
        assertFalse(
            RealtimeSubscriptionGuard.shouldStartScoped(
                currentKey = "room-1",
                targetKey = "room-1",
                isJobActive = true
            )
        )
    }

    @Test
    fun scopedStreamResubscribesWhenTargetChangesOrJobStopped() {
        assertTrue(
            RealtimeSubscriptionGuard.shouldStartScoped(
                currentKey = "room-1",
                targetKey = "room-2",
                isJobActive = true
            )
        )
        assertTrue(
            RealtimeSubscriptionGuard.shouldStartScoped(
                currentKey = "room-1",
                targetKey = "room-1",
                isJobActive = false
            )
        )
    }

    @Test
    fun scopedStreamRejectsBlankTargetKey() {
        assertFalse(
            RealtimeSubscriptionGuard.shouldStartScoped(
                currentKey = null,
                targetKey = "   ",
                isJobActive = false
            )
        )
    }
}
