package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.data.local.AppRoomDatabase
import co.znxdnd.echotalk.data.local.OfflineQueueManager
import co.znxdnd.echotalk.data.local.entity.PendingQueueEntity
import co.znxdnd.echotalk.data.model.ChatMessage
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OutboxOrderTest {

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
    fun queuedMessagesSendStrictlyFifoAndNeverJumpFailedHeadOfLine() = runBlocking {
        var virtualClock = 10_000L
        var failFirstMessage = true
        val sentTexts = mutableListOf<String>()

        val queue = OfflineQueueManager.createForTesting(
            context = context,
            dao = db.pendingQueueDao(),
            activeOwnerProvider = { "owner-fifo" },
            nowProvider = { virtualClock }
        ) { task ->
            if (task.text == "msg-1" && failFirstMessage) {
                Result.failure(IOException("Temporary timeout"))
            } else {
                sentTexts.add(task.text)
                Result.success(
                    ChatMessage(
                        id = task.id,
                        sender = task.senderName,
                        text = task.text,
                        timestamp = "10:00 AM",
                        timestampMillis = task.timestamp
                    )
                )
            }
        }

        // Enqueue 3 messages sequentially while head fails on first flush attempt
        virtualClock = 10_000L
        queue.enqueueMessage(recipientId = "partner-1", senderName = "Me", text = "msg-1", ownerAccountId = "owner-fifo")
        virtualClock = 10_005L
        queue.enqueueMessage(recipientId = "partner-1", senderName = "Me", text = "msg-2", ownerAccountId = "owner-fifo")
        virtualClock = 10_010L
        queue.enqueueMessage(recipientId = "partner-1", senderName = "Me", text = "msg-3", ownerAccountId = "owner-fifo")

        // Flush while msg-1 fails: msg-2 and msg-3 MUST NOT overtake msg-1
        val deliveredAttempt1 = queue.flushQueue()
        assertEquals(0, deliveredAttempt1)
        assertEquals(emptyList<String>(), sentTexts)
        assertEquals(3, db.pendingQueueDao().getAllForOwnerList("owner-fifo").size)

        // Advance virtual clock past backoff & restore network -> all 3 deliver strictly FIFO
        failFirstMessage = false
        virtualClock += 15_000L
        val deliveredAttempt2 = queue.flushQueue()
        assertEquals(3, deliveredAttempt2)
        assertEquals(listOf("msg-1", "msg-2", "msg-3"), sentTexts)
        assertEquals(0, db.pendingQueueDao().getAllForOwnerList("owner-fifo").size)
    }
}
