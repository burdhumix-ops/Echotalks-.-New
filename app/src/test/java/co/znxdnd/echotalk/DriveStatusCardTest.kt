package co.znxdnd.echotalk

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import co.znxdnd.echotalk.ui.screens.storage.DriveConnectionStatusCard
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DriveStatusCardTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun setUp() {
        RobolectricTestCleanup.repairComposeSnapshotPipeline()
    }

    @After
    fun tearDown() {
        RobolectricTestCleanup.repairComposeSnapshotPipeline()
    }

    @Test
    fun `status card renders disconnected state and connect trigger`() {
        var clicked = false
        composeRule.setContent {
            MaterialTheme {
                DriveConnectionStatusCard(
                    isConnected = false,
                    driveEmail = null,
                    signedInGoogleEmail = "user@gmail.com",
                    backupStatus = "Not backed up yet",
                    onManageOrConnect = { clicked = true }
                )
            }
        }

        composeRule.onNodeWithTag("settings_drive_status_badge").assertTextEquals("Disconnected")
        composeRule.onNodeWithTag("settings_drive_action_button").performClick()
        assertTrue(clicked)
    }

    @Test
    fun `status card renders connected state and account mismatch switch button`() {
        var switched = false
        composeRule.setContent {
            MaterialTheme {
                DriveConnectionStatusCard(
                    isConnected = true,
                    driveEmail = "drive-alt@gmail.com",
                    signedInGoogleEmail = "primary@gmail.com",
                    backupStatus = "Last backed up Today",
                    onManageOrConnect = {},
                    onSwitchAccount = { switched = true }
                )
            }
        }

        composeRule.onNodeWithTag("settings_drive_status_badge").assertTextEquals("Connected")
        composeRule.onNodeWithTag("drive_account_mismatch_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("drive_switch_account_button").performClick()
        assertTrue(switched)
    }
}
