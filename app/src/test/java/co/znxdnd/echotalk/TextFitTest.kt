package co.znxdnd.echotalk

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.ui.components.EchoBodyText
import co.znxdnd.echotalk.ui.components.EchoPill
import co.znxdnd.echotalk.ui.components.EchoSingleLineTitle
import co.znxdnd.echotalk.ui.components.MusicAction
import co.znxdnd.echotalk.ui.components.MusicMessageCard
import co.znxdnd.echotalk.ui.components.MusicMessageUi
import co.znxdnd.echotalk.ui.components.PlaybackUi
import co.znxdnd.echotalk.ui.components.SourcePill
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TextFitTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun musicCardAndPillsRenderSafelyAt200PercentFontScaleAndNarrowWidth() {
        var clicked = false
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = 2f)) {
                MaterialTheme {
                    Box(modifier = Modifier.width(260.dp)) {
                        MusicMessageCard(
                            music = MusicMessageUi(
                                trackRef = "fit-1",
                                title = "A Very Long Track Title That Must Ellipsize Cleanly",
                                artist = "Ensemble Of Extremely Long Artist Names",
                                artworkUrl = "",
                                sourceLabel = "Shared file",
                                durationSeconds = 245,
                                isOnlineOnly = true,
                                isOfflineAvailable = false
                            ),
                            playback = PlaybackUi(
                                isActive = true,
                                isPlaying = false,
                                isBuffering = false,
                                positionSeconds = 65,
                                durationSeconds = 245,
                                hasQueue = true,
                                canListenTogether = true
                            ),
                            onAction = { if (it is MusicAction.TogglePlay) clicked = true }
                        )
                    }
                }
            }
        }
        composeRule.onNodeWithText("Shared file").assertIsDisplayed()
        composeRule.onNodeWithText("Plays while EchoTalk is open.").assertIsDisplayed()
        composeRule.onNodeWithText("1:05").assertIsDisplayed()
        composeRule.onNodeWithText("4:05").assertIsDisplayed()
        assertTrue(!clicked)
    }

    @Test
    fun safeTextShapesDisplayAtLargeFontScale() {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = 2f)) {
                MaterialTheme {
                    Box(modifier = Modifier.width(240.dp)) {
                        EchoPill(label = "Licensed")
                        EchoSingleLineTitle(text = "Single Line Title Overflow Example")
                        EchoBodyText(text = "Body copy wraps naturally across multiple lines without compressing letter spacing.")
                        SourcePill(label = "Online only", isOnlineOnly = true)
                    }
                }
            }
        }
        composeRule.onNodeWithText("Licensed").assertIsDisplayed()
        composeRule.onNodeWithText("Online only").assertIsDisplayed()
        composeRule.onNodeWithText("Body copy wraps naturally across multiple lines without compressing letter spacing.")
            .assertIsDisplayed()
    }
}
