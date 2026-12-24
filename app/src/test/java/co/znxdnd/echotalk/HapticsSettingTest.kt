package co.znxdnd.echotalk

import android.content.Context
import android.view.View
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.utils.EchoHaptics
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HapticsSettingTest {

    private class RecordingView(context: Context) : View(context) {
        val feedbackCalls = mutableListOf<Int>()
        override fun performHapticFeedback(feedbackConstant: Int): Boolean {
            feedbackCalls.add(feedbackConstant)
            return true
        }
    }

    @Test
    fun echoHapticsSuppressesAllFeedbackWhenDisabledAndFiresWhenEnabled() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val view = RecordingView(context)

        EchoHaptics.tick(view, enabled = false)
        EchoHaptics.confirm(view, enabled = false)
        EchoHaptics.reject(view, enabled = false)
        assertEquals(0, view.feedbackCalls.size)

        EchoHaptics.tick(view, enabled = true)
        EchoHaptics.confirm(view, enabled = true)
        EchoHaptics.reject(view, enabled = true)
        assertEquals(3, view.feedbackCalls.size)
    }

    @Test
    fun noUiFileBypassesEchoHapticsWithRawPerformHapticFeedback() {
        val root = listOf(File("src/main/java"), File("app/src/main/java")).first { it.exists() }
        val offenders = root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filter { it.name != "EchoHaptics.kt" && it.name != "EchoHapticManager.kt" }
            .filter { it.readText().contains("performHapticFeedback(") }
            .map { it.name }
            .toList()

        assertEquals("Unexpected raw performHapticFeedback calls: $offenders", emptyList<String>(), offenders)
    }
}
