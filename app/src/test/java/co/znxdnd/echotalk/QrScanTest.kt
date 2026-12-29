package co.znxdnd.echotalk

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import co.znxdnd.echotalk.ui.screens.profile.QrScanOutcome
import co.znxdnd.echotalk.ui.screens.profile.QrScanSheet
import co.znxdnd.echotalk.ui.screens.profile.parseScannedProfileLink
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QrScanTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun parserOnlyAcceptsCanonicalEchoTalkProfileLinks() {
        val valid = parseScannedProfileLink("echotalk://user/Maya_01")
        assertTrue(valid is QrScanOutcome.ProfileFound)
        assertEquals("maya_01", (valid as QrScanOutcome.ProfileFound).username)
        assertEquals(QrScanOutcome.NotAProfileLink, parseScannedProfileLink("https://example.com/u/maya"))
    }

    @Test
    fun qrSheetShowsCameraRationaleBeforeRequestingPermission() {
        composeTestRule.setContent {
            EchoTalkTheme {
                QrScanSheet(
                    onProfileScanned = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("qr_scan_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("qr_permission_rationale").assertIsDisplayed()
        composeTestRule.onNodeWithTag("qr_allow_camera_btn").assertIsDisplayed()
    }
}
