package co.znxdnd.echotalk

import co.znxdnd.echotalk.translation.liveTranslationPreview
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LivePreviewTest {
    @Test
    fun debouncesKeystrokesAndCancelsStaleTranslations() = runTest {
        val composer = MutableStateFlow("")
        val liveOn = MutableStateFlow(true)
        val emitted = mutableListOf<String?>()
        val calls = mutableListOf<String>()

        val job = launch {
            liveTranslationPreview(composer, liveOn) { text ->
                calls.add(text)
                delay(50L)
                "TR:$text"
            }.collect { emitted.add(it) }
        }

        composer.value = "h"
        advanceTimeBy(300L)
        composer.value = "he"
        advanceTimeBy(300L)
        composer.value = "hello"
        advanceTimeBy(750L)
        runCurrent()

        assertEquals(listOf("hello"), calls)
        assertEquals("TR:hello", emitted.last())

        liveOn.value = false
        advanceTimeBy(750L)
        runCurrent()
        assertEquals(null, emitted.last())
        job.cancel()
    }
}
