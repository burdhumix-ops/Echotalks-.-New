package co.znxdnd.echotalk

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.translation.TranslationLine
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TranslationLineLayoutTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun reservesMinimumHeightBeforeTranslationArrives() {
        val textState = mutableStateOf<String?>(null)
        rule.setContent {
            MaterialTheme {
                TranslationLine(translation = textState.value)
            }
        }
        val emptyBounds = rule.onNodeWithTag("translation_line_container").getUnclippedBoundsInRoot()
        val emptyHeight = emptyBounds.bottom - emptyBounds.top
        assertTrue("Expected reserved height >= 20.dp, got $emptyHeight", emptyHeight >= 20.dp)

        textState.value = "Hola"
        rule.waitForIdle()
        val filledBounds = rule.onNodeWithTag("translation_line_container").getUnclippedBoundsInRoot()
        val filledHeight = filledBounds.bottom - filledBounds.top
        assertTrue("Expected height >= 20.dp after text arrives", filledHeight >= 20.dp)
    }
}
