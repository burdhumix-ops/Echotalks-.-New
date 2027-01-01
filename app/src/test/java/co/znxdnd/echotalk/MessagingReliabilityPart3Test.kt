package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.core.cache.MessageWindow
import co.znxdnd.echotalk.core.network.ReconnectPolicy
import co.znxdnd.echotalk.data.local.AppRoomDatabase
import co.znxdnd.echotalk.data.local.OfflineQueueManager
import co.znxdnd.echotalk.data.local.OfflineQueuePolicy
import co.znxdnd.echotalk.data.local.entity.PendingQueueEntity
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.repository.RepoCore
import co.znxdnd.echotalk.utils.ErrorCategory
import co.znxdnd.echotalk.utils.ErrorRecoveryManager
import java.io.IOException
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
class MessagingReliabilityPart3Test {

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
    fun offlineQueuePolicyJitterAndReconnectDebounceStayBounded() {
        val low = OfflineQueuePolicy.computeJitteredBackoffDelayMs(retryCount = 0, jitterFraction = 0.2f, randomUnit = 0.0)
        val high = OfflineQueuePolicy.computeJitteredBackoffDelayMs(retryCount = 0, jitterFraction = 0.2f, randomUnit = 1.0)
        assertTrue("Expected >= BASE_BACKOFF_MS, got $low", low >= OfflineQueuePolicy.BASE_BACKOFF_MS)
        assertTrue("Expected <= 1200ms, got $high", high <= 1_200L)

        val capped = OfflineQueuePolicy.computeJitteredBackoffDelayMs(retryCount = 20, jitterFraction = 0.25f, randomUnit = 1.0)
        assertEquals(OfflineQueuePolicy.MAX_BACKOFF_MS, capped)

        assertTrue(OfflineQueuePolicy.shouldTriggerReconnectFlush(nowMs = 1_000L, lastFlushTriggerMs = 0L))
        assertFalse(OfflineQueuePolicy.shouldTriggerReconnectFlush(nowMs = 2_000L, lastFlushTriggerMs = 1_000L, debounceMs = 1_500L))
        assertTrue(OfflineQueuePolicy.shouldTriggerReconnectFlush(nowMs = 2_500L, lastFlushTriggerMs = 1_000L, debounceMs = 1_500L))
    }

    @Test
    fun fifoOrderHoldsFailedThreadWhileUnrelatedThreadStillDispatches() = runBlocking {
        var currentNow = 10_000L
        val sentIds = mutableListOf<String>()
        var failFirstPartnerA = true

        val queue = OfflineQueueManager.createForTesting(
            context = context,
            dao = db.pendingQueueDao(),
            activeOwnerProvider = { "owner-fifo" },
            nowProvider = { currentNow }
        ) { task ->
            if (task.id == "dm-a-1" && failFirstPartnerA) {
                Result.failure(IOException("transient timeout"))
            } else {
                sentIds.add(task.id)
                Result.success(
                    ChatMessage(
                        id = task.id,
                        sender = task.senderName,
                        text = task.text,
                        timestamp = "12:00 PM",
                        status = "sent",
                        timestampMillis = task.timestamp,
                        clientMsgId = task.idempotencyKey
                    )
                )
            }
        }

        queue.enqueueMessage(recipientId = "partner-A", senderName = "Me", text = "First", clientMsgId = "dm-a-1", ownerAccountId = "owner-fifo")
        currentNow += 10L
        queue.enqueueMessage(recipientId = "partner-A", senderName = "Me", text = "Second", clientMsgId = "dm-a-2", ownerAccountId = "owner-fifo")
        currentNow += 10L
        queue.enqueueMessage(recipientId = "partner-B", senderName = "Me", text = "Other chat", clientMsgId = "dm-b-1", ownerAccountId = "owner-fifo")

        val firstPassDispatched = queue.flushQueue()
        assertEquals(1, firstPassDispatched)
        assertEquals(listOf("dm-b-1"), sentIds)

        val remainingAfterFirstPass = db.pendingQueueDao().getAllForOwnerList("owner-fifo").associateBy { it.id }
        val a1 = remainingAfterFirstPass.getValue("dm-a-1")
        val a2 = remainingAfterFirstPass.getValue("dm-a-2")
        assertEquals(PendingQueueEntity.STATUS_FAILED, a1.status)
        assertEquals(1, a1.retryCount)
        // Second message in same thread was held back cleanly in PENDING without burning retryCount
        assertEquals(PendingQueueEntity.STATUS_PENDING, a2.status)
        assertEquals(0, a2.retryCount)
        assertNull(a2.claimToken)

        // Once backoff passes and network recovers, partner-A drains in exact chronological order
        failFirstPartnerA = false
        currentNow += 60_000L
        val secondPassDispatched = queue.flushQueue()
        assertEquals(2, secondPassDispatched)
        assertEquals(listOf("dm-b-1", "dm-a-1", "dm-a-2"), sentIds)
        assertTrue(db.pendingQueueDao().getAllForOwnerList("owner-fifo").isEmpty())
    }

    @Test
    fun duplicateTextQueuedMessagesKeepSeparateIdentitiesAndReconcileByClientMsgId() {
        val msg1 = ChatMessage(
            id = "client-1",
            clientMsgId = "client-1",
            sender = "Me",
            text = "ok",
            timestamp = "10:00 AM",
            status = "sending",
            timestampMillis = 1_000L
        )
        val msg2 = ChatMessage(
            id = "client-2",
            clientMsgId = "client-2",
            sender = "Me",
            text = "ok",
            timestamp = "10:00 AM",
            status = "sending",
            timestampMillis = 2_000L
        )

        assertFalse(RepoCore.matchesMessageIdentity(msg1, msg2))

        val threadAfterLocalQueue = listOf(msg1, msg2)
        val remoteAckForFirst = ChatMessage(
            id = "server-uuid-1",
            clientMsgId = "client-1",
            sender = "Me",
            text = "ok",
            timestamp = "10:00 AM",
            status = "sent",
            timestampMillis = 1_000L
        )

        val updated = RepoCore.upsertMessageInThread(threadAfterLocalQueue, remoteAckForFirst)
        assertEquals(2, updated.size)
        assertEquals("server-uuid-1", updated[0].id)
        assertEquals("sent", updated[0].status)
        assertEquals("client-2", updated[1].id)
        assertEquals("sending", updated[1].status)
    }

    @Test
    fun messageWindowAndReconnectPolicyPreventUnboundedGrowthAndBusyLoops() {
        val many = (1..350).map { idx ->
            ChatMessage(
                id = "m-$idx",
                sender = "Me",
                text = "Message $idx",
                timestamp = "12:00 PM",
                timestampMillis = idx.toLong()
            )
        }
        val slice = MessageWindow.capLatest(many)
        assertEquals(MessageWindow.MAX_WINDOW_SIZE, slice.visibleMessages.size)
        assertTrue(slice.hasOlderMessages)
        assertEquals("m-51", slice.visibleMessages.first().id)
        assertEquals("m-350", slice.visibleMessages.last().id)

        val policy = ReconnectPolicy()
        assertTrue(policy.shouldPauseReconnect(isOnline = false))
        val d0 = policy.recordFailureAndComputeDelay(randomUnit = 0.5)
        val d1 = policy.recordFailureAndComputeDelay(randomUnit = 0.5)
        assertTrue("Expected backoff to grow: d0=$d0 d1=$d1", d1 > d0)
        policy.reset()
        assertEquals(0, policy.currentAttempt())
    }

    @Test
    fun errorRecoveryDistinguishesTransientFromPermanentFailures() {
        assertEquals(ErrorCategory.NETWORK, ErrorRecoveryManager.classifyError(IOException("timeout")))
        assertTrue(ErrorRecoveryManager.isRecoverable(ErrorCategory.NETWORK))

        assertEquals(ErrorCategory.PERMISSION, ErrorRecoveryManager.classifyError(RuntimeException("42501 row-level security")))
        assertFalse(ErrorRecoveryManager.isRecoverable(ErrorCategory.PERMISSION))

        assertEquals(ErrorCategory.VALIDATION, ErrorRecoveryManager.classifyError(RuntimeException("23514 check constraint")))
        assertFalse(ErrorRecoveryManager.isRecoverable(ErrorCategory.VALIDATION))
    }
}
