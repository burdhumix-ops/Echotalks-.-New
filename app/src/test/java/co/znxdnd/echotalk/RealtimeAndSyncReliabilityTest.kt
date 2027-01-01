package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.data.local.AppRoomDatabase
import co.znxdnd.echotalk.data.local.OfflineQueueManager
import co.znxdnd.echotalk.data.local.SyncManager
import co.znxdnd.echotalk.data.local.SyncState
import co.znxdnd.echotalk.data.local.entity.PendingQueueEntity
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.data.model.MusicTrackCodec
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import co.znxdnd.echotalk.data.remote.RealtimeSubscriptionGuard
import co.znxdnd.echotalk.data.repository.DemoFixtures
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RealtimeAndSyncReliabilityTest {

    private val testDispatcher = RobolectricTestCleanup.createTestDispatcher()
    private lateinit var context: Context
    private lateinit var db: AppRoomDatabase

    @Before
    fun setUp() {
        RobolectricTestCleanup.setUpDeterministicTest(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        db = AppRoomDatabase.createInMemory(context)
    }

    @After
    fun tearDown() {
        OfflineQueueManager.resetForTesting()
        db.close()
        RobolectricTestCleanup.tearDownDeterministicTest(testDispatcher)
    }

    @Test
    fun shouldReconnectChannelDetectsUnsubscribedEvenWhenJobStillActive() {
        // Healthy only when channel exists, job is active, AND subscribe actually succeeded
        assertFalse(
            RealtimeSubscriptionGuard.shouldReconnectChannel(
                hasChannel = true,
                isJobActive = true,
                isSubscribed = true
            )
        )
        // Missing channel ref
        assertTrue(
            RealtimeSubscriptionGuard.shouldReconnectChannel(
                hasChannel = false,
                isJobActive = true,
                isSubscribed = true
            )
        )
        // Coroutine died
        assertTrue(
            RealtimeSubscriptionGuard.shouldReconnectChannel(
                hasChannel = true,
                isJobActive = false,
                isSubscribed = true
            )
        )
        // Timed-out / failed subscribe while job still suspended
        assertTrue(
            RealtimeSubscriptionGuard.shouldReconnectChannel(
                hasChannel = true,
                isJobActive = true,
                isSubscribed = false
            )
        )
    }

    @Test
    fun reconnectBackoffIsExponentialCappedAndJitterBounded() {
        assertEquals(1_500L, RealtimeSubscriptionGuard.computeReconnectDelayMs(0, 0.0))
        assertEquals(3_000L, RealtimeSubscriptionGuard.computeReconnectDelayMs(1, 0.0))
        assertEquals(6_000L, RealtimeSubscriptionGuard.computeReconnectDelayMs(2, 0.0))
        assertEquals(12_000L, RealtimeSubscriptionGuard.computeReconnectDelayMs(3, 0.0))
        assertEquals(24_000L, RealtimeSubscriptionGuard.computeReconnectDelayMs(4, 0.0))
        assertEquals(30_000L, RealtimeSubscriptionGuard.computeReconnectDelayMs(5, 0.0))
        assertEquals(30_000L, RealtimeSubscriptionGuard.computeReconnectDelayMs(99, 0.25))
        // Negative attempt clamps safely to 0
        assertEquals(1_500L, RealtimeSubscriptionGuard.computeReconnectDelayMs(-4, -0.5))
        // Jitter adds up to 25% without exceeding max cap
        val jittered = RealtimeSubscriptionGuard.computeReconnectDelayMs(2, 0.25)
        assertEquals(7_500L, jittered)
    }

    @Test
    fun boundedPresenceSnapshotCachePreventsUnboundedMemoryGrowth() {
        var cache = emptyMap<String, String>()
        // Simulate 5,000 unique users sending presence updates during a long all-day session
        for (i in 0 until 5_000) {
            cache = RealtimeSubscriptionGuard.putBoundedSnapshot(
                current = cache,
                key = "user-$i",
                value = "online-$i",
                maxSize = RealtimeSubscriptionGuard.MAX_PROFILE_PRESENCE_CACHE_SIZE
            )
            assertTrue(
                "Presence cache exceeded max bound at i=$i: size=${cache.size}",
                cache.size <= RealtimeSubscriptionGuard.MAX_PROFILE_PRESENCE_CACHE_SIZE
            )
        }
        assertEquals(RealtimeSubscriptionGuard.MAX_PROFILE_PRESENCE_CACHE_SIZE, cache.size)
        // Oldest entries were evicted, newest remain
        assertNull(cache["user-0"])
        assertNull(cache["user-4499"])
        assertEquals("online-4500", cache["user-4500"])
        assertEquals("online-4999", cache["user-4999"])

        // Touching an existing key promotes it so it isn't evicted next
        cache = RealtimeSubscriptionGuard.putBoundedSnapshot(
            current = cache,
            key = "user-4500",
            value = "online-4500-refreshed",
            maxSize = RealtimeSubscriptionGuard.MAX_PROFILE_PRESENCE_CACHE_SIZE
        )
        cache = RealtimeSubscriptionGuard.putBoundedSnapshot(
            current = cache,
            key = "user-5000",
            value = "online-5000",
            maxSize = RealtimeSubscriptionGuard.MAX_PROFILE_PRESENCE_CACHE_SIZE
        )
        assertEquals("online-4500-refreshed", cache["user-4500"])
        assertNull(cache["user-4501"])
    }

    @Test
    fun flushQueueRevertsClaimOnCancellationWithoutBurningRetryCount() = runBlocking {
        var shouldCancel = true
        val queue = OfflineQueueManager.createForTesting(
            context = context,
            dao = db.pendingQueueDao(),
            activeOwnerProvider = { "owner-cancel" },
            nowProvider = { 1_000L }
        ) { task ->
            if (shouldCancel) {
                throw CancellationException("caller cancelled mid-flush")
            }
            Result.success(
                ChatMessage(
                    id = task.id,
                    sender = task.senderName,
                    text = task.text,
                    timestamp = "12:00 PM",
                    timestampMillis = task.timestamp
                )
            )
        }

        queue.enqueueMessage(
            recipientId = "partner-c",
            senderName = "Me",
            text = "Important message",
            ownerAccountId = "owner-cancel"
        )

        var caughtCancellation = false
        try {
            queue.flushQueue()
        } catch (_: CancellationException) {
            caughtCancellation = true
        }
        assertTrue("CancellationException must propagate cleanly", caughtCancellation)

        val afterCancel = db.pendingQueueDao().getAllForOwnerList("owner-cancel").single()
        assertEquals(PendingQueueEntity.STATUS_PENDING, afterCancel.status)
        assertEquals(0, afterCancel.retryCount)
        assertNull(afterCancel.claimToken)
        assertEquals(0L, afterCancel.nextRetryAtMs)

        // Subsequent flush succeeds cleanly
        shouldCancel = false
        assertEquals(1, queue.flushQueue())
        assertEquals(0, db.pendingQueueDao().getAllForOwnerList("owner-cancel").size)
    }

    @Test
    fun queuedRoomMessagePreservesSafetyAndMusicMetadata() = runBlocking {
        val track = MusicTrack(
            videoId = "abc123xyz",
            title = "Midnight Rain",
            artist = "Echo",
            thumbnailUrl = "https://example.com/thumb.jpg",
            durationSeconds = 185
        )
        val original = ChatMessage(
            id = "room-msg-rich-1",
            sender = "Me",
            text = "check this track",
            timestamp = "12:00 PM",
            stickerPackId = MusicTrackCodec.encode(track),
            safetyCaseId = "case-42",
            safetyBlurred = true,
            isMusic = true,
            musicTrack = track,
            timestampMillis = 2_000L
        )
        val queue = OfflineQueueManager.createForTesting(
            context = context,
            dao = db.pendingQueueDao(),
            activeOwnerProvider = { "owner-meta" },
            nowProvider = { 2_000L }
        )

        val entity = queue.enqueueRoomMessage(
            roomId = "room-1",
            senderName = "Me",
            message = original,
            ownerAccountId = "owner-meta"
        )
        val rebuilt = queue.buildDraftMessage(entity)
        assertTrue(rebuilt.isMusic)
        assertEquals(track.videoId, rebuilt.musicTrack?.videoId)
        assertEquals("case-42", rebuilt.safetyCaseId)
        assertTrue(rebuilt.safetyBlurred)
    }

    @Test
    fun syncManagerSessionEndResetsInFlightGuardCleanly() {
        val syncManager = SyncManager.getInstance(context)
        syncManager.triggerSyncNow()
        syncManager.clearForSessionEnd()
        assertEquals(SyncState.IDLE, syncManager.syncState.value)
        assertEquals(0L, syncManager.lastSyncTimestamp.value)
        assertNull(syncManager.lastError.value)
    }

    @Test
    fun defaultUserAndFixturesHaveNoEchoTalkerOrHardcodedAvatarData() {
        val defaultUser = User(id = "", name = "")
        assertFalse(defaultUser.handle.contains("echotalker", ignoreCase = true))
        assertEquals("", defaultUser.handle)
        assertEquals("", defaultUser.avatarUrl)

        for (user in DemoFixtures.initialUsers) {
            assertFalse("Fixture name must not be EchoTalker: ${user.name}", user.name.contains("echotalker", ignoreCase = true))
            assertFalse("Fixture handle must not be @echotalker: ${user.handle}", user.handle.contains("echotalker", ignoreCase = true))
            assertEquals("Fixture avatarUrl must be blank for ${user.id}", "", user.avatarUrl)
            assertTrue("Fixture photos must be empty for ${user.id}", user.photos.isEmpty())
            assertEquals("Fixture bannerUrl must be blank for ${user.id}", "", user.bannerUrl)
        }
    }

    @Test
    fun personalizationManagerThrowsClearIllegalArgumentWhenUninitializedWithoutContext() {
        PersonalizationManager.resetForTesting()
        var thrown: Throwable? = null
        try {
            PersonalizationManager.getInstance(null)
        } catch (t: Throwable) {
            thrown = t
        }
        assertTrue(
            "Expected IllegalArgumentException instead of NPE, got $thrown",
            thrown is IllegalArgumentException
        )
        assertTrue(
            thrown?.message?.contains("Context") == true
        )
    }
}
