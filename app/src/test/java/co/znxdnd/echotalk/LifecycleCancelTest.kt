package co.znxdnd.echotalk

import co.znxdnd.echotalk.reliability.RealtimeHub
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LifecycleCancelTest {

    @Test
    fun realtimeHubStartsOnceAndCancelsJobOnlyWhenLastSubscriberReleases() = runTest {
        RealtimeHub.resetForTests()
        var startedCount = 0
        val job = Job()

        RealtimeHub.acquire("room:1") {
            startedCount++
            job
        }
        RealtimeHub.acquire("room:1") {
            startedCount++
            Job()
        }

        assertEquals(1, startedCount)
        assertEquals(1, RealtimeHub.activeTopicsCount())

        RealtimeHub.release("room:1")
        assertTrue(!job.isCancelled)
        assertEquals(1, RealtimeHub.activeTopicsCount())

        RealtimeHub.release("room:1")
        assertTrue(job.isCancelled)
        assertEquals(0, RealtimeHub.activeTopicsCount())
    }
}
