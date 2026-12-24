package co.znxdnd.echotalk

import co.znxdnd.echotalk.reliability.throttlePresence
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

class PresenceThrottleTest {

    @Test
    fun throttlePresenceDropsRapidDuplicateEvents() = runTest {
        val emissions = flow {
            emit(true)
            emit(true)
            delay(200L)
            emit(false)
            delay(1_200L)
            emit(true)
            delay(1_200L)
        }.throttlePresence(periodMs = 1_000L).toList()

        assertTrue(emissions.isNotEmpty())
        assertTrue(emissions.size <= 3)
    }
}
