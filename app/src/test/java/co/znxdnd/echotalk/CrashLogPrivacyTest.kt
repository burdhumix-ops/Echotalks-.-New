package co.znxdnd.echotalk

import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.core.debug.LocalCrashLog
import co.znxdnd.echotalk.ui.screens.settings.SettingsReportProblemDialog
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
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
@Config(sdk = [36], application = EchoTalkApplication::class)
class CrashLogPrivacyTest {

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
    fun crashLogRingBufferCapsAt20AndScrubsUrlsPathsEmails() {
        val context = ApplicationProvider.getApplicationContext<EchoTalkApplication>()
        LocalCrashLog.clearAll(context)
        try {
            val dirtyException = IllegalStateException(
                "User alice@example.com failed opening /data/user/0/secret/chat.db https://private.example/token=xyz\nsecret second line message"
            )
            repeat(25) {
                LocalCrashLog.recordException(context, dirtyException)
                Thread.sleep(2)
            }
            val files = LocalCrashLog.listLogs(context)
            assertEquals(LocalCrashLog.MAX_CRASH_LOGS, files.size)

            val summary = LocalCrashLog.buildSanitizedBundleSummary(context)
            assertTrue(summary.contains("IllegalStateException"))
            assertFalse(summary.contains("alice@example.com"))
            assertFalse(summary.contains("https://private.example"))
            assertFalse(summary.contains("/data/user/0/secret/chat.db"))
            assertFalse(summary.contains("secret second line message"))
        } finally {
            LocalCrashLog.clearAll(context)
        }
    }

    @Test
    fun diagnosticsSharingSwitchDefaultsOffUntilUserOptsIn() {
        composeRule.setContent {
            EchoTalkTheme {
                SettingsReportProblemDialog(onDismiss = {})
            }
        }
        composeRule.waitForIdle()

        val toggle = composeRule.onNodeWithTag("settings_diagnostics_opt_in_switch")
        toggle.assertIsDisplayed()
        toggle.assertIsOff()
    }
}
