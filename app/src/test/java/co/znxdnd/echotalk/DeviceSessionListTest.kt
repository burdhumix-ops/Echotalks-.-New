package co.znxdnd.echotalk

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.data.remote.SignedInDeviceSession
import co.znxdnd.echotalk.data.remote.SupabaseAuthService
import co.znxdnd.echotalk.ui.screens.settings.DeviceSessionsSheet
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DeviceSessionListTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = RobolectricTestCleanup.createTestDispatcher()
    private lateinit var context: Context

    @Before
    fun setUp() {
        RobolectricTestCleanup.setUpDeterministicTest(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        RobolectricTestCleanup.tearDownDeterministicTest(testDispatcher)
    }

    @Test
    fun parseSignedInSessionsJson_marksCurrentDeviceAndExcludesDeviceMetadata() {
        val raw = JsonArray(
            listOf(
                buildJsonObject {
                    put("id", "sess-other")
                    put("created_at", "2026-12-20T10:00:00Z")
                    put("updated_at", "2026-12-20T12:00:00Z")
                    put("ip", "192.168.1.44")
                    put("user_agent", "Pixel 9 Pro")
                },
                buildJsonObject {
                    put("id", "sess-current")
                    put("created_at", "2026-12-21T08:00:00Z")
                    put("updated_at", "2026-12-21T09:00:00Z")
                }
            )
        )
        val parsed = SupabaseAuthService.getInstance(context).parseSignedInSessionsJson(raw, "sess-current")
        assertEquals(2, parsed.size)
        assertTrue(parsed.first().isThisDevice)
        assertEquals("sess-current", parsed.first().sessionId)
        assertFalse(parsed.last().isThisDevice)
    }

    @Test
    fun deviceSessionsSheet_showsThisDeviceBadgeAndSignsOutOtherSessions() {
        var signedOutOthersCalled = false
        val mockSessions = listOf(
            SignedInDeviceSession("s1", isThisDevice = true, signedInAtIso = "2026-12-21T10:00:00Z", updatedAtIso = null),
            SignedInDeviceSession("s2", isThisDevice = false, signedInAtIso = "2026-12-20T10:00:00Z", updatedAtIso = null)
        )

        composeRule.setContent {
            EchoTalkTheme {
                DeviceSessionsSheet(
                    onDismiss = {},
                    sessionsOverride = mockSessions,
                    onSignOutOthers = {
                        signedOutOthersCalled = true
                        Result.success(Unit)
                    }
                )
            }
        }
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)

        composeRule.onNodeWithTag("device_session_this_device_badge").assertIsDisplayed()
        composeRule.onNodeWithText("Current session").assertIsDisplayed()
        composeRule.onNodeWithText("Active session").assertIsDisplayed()
        composeRule.onNodeWithTag("devices_sign_out_others_button").performClick()
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)

        assertTrue(signedOutOthersCalled)
        composeRule.onNodeWithTag("devices_status_notice").assertIsDisplayed()
    }
}
