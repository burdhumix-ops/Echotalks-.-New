package co.znxdnd.echotalk

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.model.PartitionedFriendRequests
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.remote.SupabaseMappers
import co.znxdnd.echotalk.data.repository.CrewLoadState
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.screens.requests.MessageRequestsHub
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import kotlinx.coroutines.runBlocking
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
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class RequestPrivacyControlsTest {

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
    fun nobodyDmPermissionMapsAndSyncsWithoutFakingSuccessOnBlock() {
        assertEquals("Nobody", SupabaseMappers.dmPermissionsToUi("nobody"))
        assertEquals("Approved Connections", SupabaseMappers.dmPermissionsToUi("friends"))
        assertEquals("Everyone", SupabaseMappers.dmPermissionsToUi("everyone"))

        runBlocking {
            val repo = EchoTalkRepository.getInstance()
            repo.setServerVerifiedUserForTesting(User(id = "self-p", name = "Self"))
            repo.setUsersForTesting(listOf(User(id = "blk-1", name = "Blocked", isFriend = false, friendStatus = "none")))
            EchoTalkRepository::class.java.getDeclaredField("isLocalFixtureTestSession").apply {
                isAccessible = true
                setBoolean(repo, true)
            }
            repo.blockUser("blk-1")
            val sendRes = repo.sendDM("blk-1", "Hi")
            assertFalse(sendRes.first)
            val reqRes = repo.sendFriendRequestSuspend("blk-1", confirmedByUser = true)
            assertTrue(reqRes.isFailure)
        }
    }

    @Test
    fun privacyQuickCard_togglesFriendsOnlyGhostAndOnlineStatus() {
        var selectedPerm = "Everyone"
        var ghostMode = false
        var showOnline = true
        composeRule.setContent {
            EchoTalkTheme {
                MessageRequestsHub(
                    partitioned = PartitionedFriendRequests(),
                    searchQuery = "",
                    crewLoadState = CrewLoadState.LOADED,
                    crewLoadError = null,
                    inFlightIds = emptySet(),
                    dmPermissions = selectedPerm,
                    privacySyncError = "Server sync error",
                    bottomClearance = 0.dp,
                    onRetryLoad = {},
                    onAccept = {},
                    onDecline = {},
                    onCancel = {},
                    onOpenPartner = {},
                    onUpdateDmPermissions = { selectedPerm = it },
                    onDismissPrivacyError = {},
                    ghostMode = ghostMode,
                    showOnlineStatus = showOnline,
                    onUpdateGhostMode = { ghostMode = it },
                    onUpdateShowOnlineStatus = { showOnline = it }
                )
            }
        }
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)
        composeRule.onNodeWithTag("requests_stop_messages_switch").performClick()
        assertEquals("Approved Connections", selectedPerm)
        composeRule.onNodeWithTag("requests_perm_chip_nobody").performClick()
        assertEquals("Nobody", selectedPerm)
        composeRule.onNodeWithTag("requests_perm_chip_friends").performClick()
        assertEquals("Approved Connections", selectedPerm)
        composeRule.onNodeWithTag("requests_ghost_mode_switch").performClick()
        assertTrue(ghostMode)
        composeRule.onNodeWithTag("requests_show_online_switch").performClick()
        assertFalse(showOnline)
        composeRule.onNodeWithTag("requests_privacy_card").assertIsDisplayed()
    }
}
