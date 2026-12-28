package co.znxdnd.echotalk

import android.content.Intent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.calling.CallState
import co.znxdnd.echotalk.calling.CallType
import co.znxdnd.echotalk.calling.CallUiState
import co.znxdnd.echotalk.calling.IncomingCallInvite
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.remote.SupabaseAuthService
import co.znxdnd.echotalk.data.remote.SupabaseConfig
import co.znxdnd.echotalk.media.MusicPlaybackActionReceiver
import co.znxdnd.echotalk.media.MusicPlaybackManager
import co.znxdnd.echotalk.media.MusicPlaybackNotificationController
import co.znxdnd.echotalk.ui.components.CallModalDialog
import co.znxdnd.echotalk.ui.components.IncomingCallOverlay
import co.znxdnd.echotalk.ui.components.MediaLightboxDialog
import co.znxdnd.echotalk.ui.components.media.MediaViewer
import co.znxdnd.echotalk.ui.components.media.MediaViewerItem
import co.znxdnd.echotalk.ui.layout.LocalAdaptiveLayout
import co.znxdnd.echotalk.ui.layout.computeAdaptiveLayoutState
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReliabilityPolishRegressionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = RobolectricTestCleanup.createTestDispatcher()

    @Before
    fun setUp() {
        RobolectricTestCleanup.setUpDeterministicTest(testDispatcher)
    }

    @After
    fun tearDown() {
        RobolectricTestCleanup.tearDownDeterministicTest(testDispatcher)
    }

    @Test
    fun supabaseConfig_rejectsBlankPlaceholderAndServiceRoleKeys() {
        assertFalse(SupabaseConfig.isValidConfig("https://example.supabase.co", ""))
        assertFalse(SupabaseConfig.isValidConfig("https://example.supabase.co", "YOUR_KEY_HERE"))
        assertFalse(SupabaseConfig.isValidConfig("https://example.supabase.co", "placeholder_key_value_123456"))
        assertFalse(SupabaseConfig.isValidConfig("https://example.supabase.co", "sb_secret_12345678901234567890"))
        assertTrue(SupabaseConfig.isValidConfig("https://tifdmhqhoeiqcbqjcchu.supabase.co", "sb_publishable_validkey1234567890"))
        assertTrue(SupabaseConfig.missingConfigErrorMessage().contains("SUPABASE_PUBLISHABLE_KEY"))

        val appEnv = File("app/.env")
        if (appEnv.exists()) {
            assertFalse(
                "app/.env must not contain the invalid dummy fallback JWT",
                appEnv.readText().contains("c94vMvQ")
            )
        }
    }

    @Test
    fun syncAccountErrorMapper_handlesKnownEdgeFunctionAndFirebaseErrors() {
        val (disabledCode, disabledMsg) = SupabaseAuthService.mapSyncAccountError(
            statusCode = 400,
            rawBody = """{"error":"PASSWORD_LOGIN_DISABLED"}"""
        )
        assertEquals("firebase_password_disabled", disabledCode)
        assertTrue(disabledMsg.contains("Firebase Console"))

        val (missingSecretCode, missingSecretMsg) = SupabaseAuthService.mapSyncAccountError(
            statusCode = 500,
            rawBody = """{"code":"server_not_configured"}"""
        )
        assertEquals("server_not_configured", missingSecretCode)
        assertTrue(missingSecretMsg.contains("FIREBASE_WEB_API_KEY"))

        val (notFoundCode, notFoundMsg) = SupabaseAuthService.mapSyncAccountError(
            statusCode = 404,
            rawBody = ""
        )
        assertEquals("http_404", notFoundCode)
        assertTrue(notFoundMsg.contains("sync-account"))

        val (invalidCredCode, _) = SupabaseAuthService.mapSyncAccountError(
            statusCode = 401,
            rawBody = """{"error":"invalid_credentials"}"""
        )
        assertEquals("sync_invalid_credentials", invalidCredCode)

        val (genericCode, genericMsg) = SupabaseAuthService.mapSyncAccountError(
            statusCode = 503,
            rawBody = "service unavailable"
        )
        assertEquals("http_503", genericCode)
        assertTrue(genericMsg.contains("503"))
    }

    @Test
    fun musicPlaybackActionReceiver_toggleBackgroundFlipsStateCleanly() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val manager = MusicPlaybackManager.getInstance()
        val initial = manager.keepPlayingInBackground.value
        val receiver = MusicPlaybackActionReceiver()
        try {
            receiver.onReceive(context, Intent(MusicPlaybackNotificationController.ACTION_TOGGLE_BACKGROUND))
            testDispatcher.scheduler.advanceUntilIdle()
            assertEquals(!initial, manager.keepPlayingInBackground.value)

            receiver.onReceive(context, Intent(MusicPlaybackNotificationController.ACTION_TOGGLE_BACKGROUND))
            testDispatcher.scheduler.advanceUntilIdle()
            assertEquals(initial, manager.keepPlayingInBackground.value)
        } finally {
            manager.setKeepPlayingInBackground(initial)
        }
    }

    @Test
    fun callModalDialog_coverLayoutKeeps48dpTouchTargetsOnAllControls() {
        val coverState = computeAdaptiveLayoutState(widthDp = 320.dp, heightDp = 400.dp)
        assertTrue(coverState.isShortAndNarrow)

        val partner = User(
            id = "partner-cover",
            name = "Elena Vance",
            handle = "@elena",
            countryCode = "US"
        )
        val uiState = CallUiState(
            callId = "call-cover-1",
            partner = partner,
            callType = CallType.VIDEO,
            state = CallState.CONNECTED,
            isCameraEnabled = true,
            statusMessage = "Connected"
        )

        composeRule.setContent {
            EchoTalkTheme {
                CompositionLocalProvider(LocalAdaptiveLayout provides coverState) {
                    CallModalDialog(
                        uiState = uiState,
                        remoteVideoTrack = null,
                        localVideoTrack = null,
                        onInitRenderer = {},
                        onToggleMute = {},
                        onToggleCamera = {},
                        onFlipCamera = {},
                        onSelectAudioRoute = {},
                        onRetryPermission = {},
                        onDismissPermissionRationale = {},
                        onEndCall = {},
                        onDismissTerminal = {}
                    )
                }
            }
        }

        listOf(
            "call_mute_button",
            "call_audio_route_button",
            "call_camera_toggle_button",
            "call_flip_camera_button",
            "call_end_button"
        ).forEach { tag ->
            composeRule.onNodeWithTag(tag)
                .assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
        }
    }

    @Test
    fun incomingCallOverlay_rendersIdentityAndInvokesAcceptRejectWithAccessibleTargets() {
        var accepted = false
        var rejected = false
        val invite = IncomingCallInvite(
            callId = "call-in-1",
            roomName = "room-in-1",
            callerId = "caller-1",
            calleeId = "callee-1",
            caller = User(
                id = "caller-1",
                name = "Marcus Chen",
                handle = "@marcus",
                countryCode = "CA"
            ),
            callType = CallType.AUDIO
        )

        composeRule.setContent {
            EchoTalkTheme {
                IncomingCallOverlay(
                    invite = invite,
                    onAccept = { accepted = true },
                    onReject = { rejected = true }
                )
            }
        }

        composeRule.onNodeWithTag("incoming_call_overlay").assertIsDisplayed()
        composeRule.onNodeWithText("Marcus Chen").assertIsDisplayed()
        composeRule.onNodeWithText("Incoming Voice Call").assertIsDisplayed()

        composeRule.onNodeWithTag("incoming_call_accept_button")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(accepted)

        composeRule.onNodeWithTag("incoming_call_reject_button")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(rejected)
    }

    @Test
    fun mediaViewer_showsCounterCaptionAndTriggersReportAndClose() {
        var reportedId: String? = null
        var dismissed = false
        val items = listOf(
            MediaViewerItem(id = "m1", imageUrl = "https://example.com/1.jpg", caption = "Morning sky"),
            MediaViewerItem(id = "m2", imageUrl = "https://example.com/2.jpg", caption = "Ocean breeze")
        )

        composeRule.setContent {
            EchoTalkTheme {
                MediaViewer(
                    items = items,
                    initialIndex = 0,
                    onDismiss = { dismissed = true },
                    onReport = { reportedId = it.id }
                )
            }
        }

        composeRule.onNodeWithText("1 / 2").assertIsDisplayed()
        composeRule.onNodeWithText("Morning sky").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Report")
            .assertIsDisplayed()
            .performClick()
        assertEquals("m1", reportedId)

        composeRule.onNodeWithTag("media_viewer_close_button")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(dismissed)
    }

    @Test
    fun mediaLightboxDialog_editInStudioMeets48dpHeightAndInvokesCallback() {
        var editedUrl: String? = null
        var dismissed = false
        val message = ChatMessage(
            id = "msg-photo-1",
            sender = "Aria",
            text = "Check this photo",
            timestamp = "12:04 PM",
            mediaUrl = "https://example.com/studio.jpg"
        )

        composeRule.setContent {
            EchoTalkTheme {
                MediaLightboxDialog(
                    message = message,
                    onDismiss = { dismissed = true },
                    onEditInStudio = { editedUrl = it }
                )
            }
        }

        composeRule.onNodeWithTag("media_lightbox_edit_studio")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals("https://example.com/studio.jpg", editedUrl)

        composeRule.onNodeWithTag("media_lightbox_save")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)

        composeRule.onNodeWithTag("media_lightbox_close")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(dismissed)
    }
}
