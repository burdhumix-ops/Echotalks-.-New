package co.znxdnd.echotalk

import androidx.compose.runtime.mutableStateOf
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.components.NavTab
import co.znxdnd.echotalk.ui.shell.MainShellUiState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp", application = EchoTalkApplication::class)
class RefactoredRepositoryAndShellTest {

    private val testDispatcher = RobolectricTestCleanup.createTestDispatcher()
    private lateinit var repo: EchoTalkRepository

    @Before
    fun setUp() {
        RobolectricTestCleanup.setUpDeterministicTest(testDispatcher)
        repo = EchoTalkRepository.getInstance()
        repo.resetForTesting()
        repo.loadDemoFixturesForTesting("u-shell-test")
    }

    @After
    fun tearDown() {
        if (::repo.isInitialized) {
            repo.resetForTesting()
        }
        RobolectricTestCleanup.tearDownDeterministicTest(testDispatcher)
    }

    @Test
    fun mainShellUiStateHandlesBlockingOverlaysBackStackAndSignOutReset() {
        val state = MainShellUiState(mutableStateOf(NavTab.DMS))
        assertFalse(state.hasBlockingOverlay(isCallIncoming = false, isCallModal = false))

        state.showMomentsOverlay = true
        state.momentsHighlightedId = "moment-99"
        assertTrue(state.hasRootOverlay)
        assertTrue(state.hasBlockingOverlay(isCallIncoming = false, isCallModal = false))

        state.handleBack(isImmersive = false)
        assertFalse(state.showMomentsOverlay)
        assertNull(state.momentsHighlightedId)
        assertEquals(NavTab.DMS, state.currentTab)

        state.handleBack(isImmersive = false)
        assertEquals(NavTab.DISCOVER, state.currentTab)

        state.currentTab = NavTab.PROFILE
        state.showSafetyCenterScreen = true
        state.showPrivacyDataScreen = true
        state.momentsHighlightedId = "moment-55"
        state.resetOnSignOut()

        assertEquals(NavTab.DISCOVER, state.currentTab)
        assertFalse(state.showSafetyCenterScreen)
        assertFalse(state.showPrivacyDataScreen)
        assertNull(state.momentsHighlightedId)
        assertFalse(state.hasRootOverlay)
    }

    @Test
    fun refactoredRepositoryDelegatesMaintainPinArchiveBlockAndClearInvariants() {
        val friends = repo.users.value.filter { it.id != repo.currentUser.value.id && it.isFriend }
        assertTrue(friends.isNotEmpty())
        val partner = friends.first()

        assertFalse(repo.isConversationPinned(partner.id))
        assertTrue(repo.togglePinConversation(partner.id))
        assertTrue(repo.isConversationPinned(partner.id))
        assertFalse(repo.togglePinConversation(partner.id))
        assertFalse(repo.isConversationPinned(partner.id))

        repo.archiveConversation(partner.id)
        assertTrue(repo.isConversationArchived(partner.id))
        repo.unarchiveConversation(partner.id)
        assertFalse(repo.isConversationArchived(partner.id))

        repo.blockUser(partner.id)
        assertTrue(repo.settings.value.blockedUsers.contains(partner.id))
        repo.unblockUser(partner.id)
        assertFalse(repo.settings.value.blockedUsers.contains(partner.id))

        val (sent, _) = repo.sendDM(partner.id, "Delegate persistence check")
        assertTrue(sent)
        assertTrue(repo.dms.value[partner.id].orEmpty().any { it.text == "Delegate persistence check" })
        repo.clearDMs(partner.id)
        assertTrue(repo.dms.value[partner.id].orEmpty().isEmpty())
    }
}
