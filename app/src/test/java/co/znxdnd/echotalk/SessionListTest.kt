package co.znxdnd.echotalk

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import co.znxdnd.echotalk.data.chat.ActiveSessionDto
import co.znxdnd.echotalk.data.remote.SignedInDeviceSession
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.ui.screens.settings.DeviceSessionsSheet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SessionListTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun decodesActiveSessionDtoWithoutDeviceOrLocationFields() {
        val raw = """{"id":"s-1","created_at":"2026-12-24T01:00:00Z","last_active_at":"2026-12-24T02:00:00Z","is_this_device":true}"""
        val dto = SupabaseClientProvider.json.decodeFromString<ActiveSessionDto>(raw)
        assertEquals("s-1", dto.id)
        assertTrue(dto.isThisDevice)
    }

    @Test
    fun hidesEndButtonForThisDeviceAndEndsOtherSession() {
        var endedId = ""
        composeRule.setContent {
            MaterialTheme {
                DeviceSessionsSheet(
                    onDismiss = {},
                    sessionsOverride = listOf(
                        SignedInDeviceSession(sessionId = "s-cur", isThisDevice = true),
                        SignedInDeviceSession(sessionId = "s-other", isThisDevice = false)
                    ),
                    onEndSession = { id ->
                        endedId = id
                        Result.success(Unit)
                    }
                )
            }
        }
        composeRule.onNodeWithTag("device_session_this_device_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("device_session_end_s-cur").assertDoesNotExist()
        composeRule.onNodeWithTag("device_session_end_s-other").performClick()
        assertEquals("s-other", endedId)
    }
}
