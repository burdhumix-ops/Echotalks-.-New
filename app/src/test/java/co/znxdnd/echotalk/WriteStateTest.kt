package co.znxdnd.echotalk

import co.znxdnd.echotalk.reliability.WriteState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WriteStateTest {

    @Test
    fun writeStateCoversIdleSavingSavedAndFailedWithMessage() {
        val states: List<WriteState> = listOf(
            WriteState.Idle,
            WriteState.Saving,
            WriteState.Saved,
            WriteState.Failed("Network unavailable")
        )
        assertEquals(4, states.size)
        val failed = states.last() as WriteState.Failed
        assertTrue(failed.message.isNotBlank())
    }
}
