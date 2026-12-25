package co.znxdnd.echotalk

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.data.experience.ExperiencePart4Store
import co.znxdnd.echotalk.data.model.PartitionedFriendRequests
import co.znxdnd.echotalk.data.personalization.PersonalizationConfig
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import co.znxdnd.echotalk.data.repository.CrewLoadState
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.repository.StoriesRepository
import co.znxdnd.echotalk.ui.screens.dms.DmInboxPane
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp", application = EchoTalkApplication::class)
class StateCoverageTest {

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
    fun dmInboxPaneRendersErrorRetryAndEmptyStatesCleanly() {
        val context = ApplicationProvider.getApplicationContext<EchoTalkApplication>()
        val repo = EchoTalkRepository.getInstance()
        repo.loadDemoFixturesForTesting("u-state-coverage")

        composeRule.setContent {
            EchoTalkTheme {
                DmInboxPane(
                    paneModifier = Modifier.fillMaxSize(),
                    repository = repo,
                    personalizationManager = remember { PersonalizationManager.getInstance(context) },
                    personalizationConfig = PersonalizationConfig(),
                    storiesRepository = remember { StoriesRepository.getInstance(context) },
                    part4Store = remember { ExperiencePart4Store.getInstance(context) },
                    part4Toggles = emptyMap(),
                    replyLaterItems = emptyList(),
                    whileAwayDismissed = true,
                    onDismissWhileAway = {},
                    users = repo.users.value,
                    currentUser = repo.currentUser.value,
                    dms = emptyMap(),
                    acceptedPartners = emptyList(),
                    requestPartners = emptyList(),
                    unreadPartners = emptyList(),
                    archivedPartners = emptyList(),
                    filteredPartners = emptyList(),
                    archivedPartnerIds = emptySet(),
                    pinnedPartnerIds = emptySet(),
                    typingParticipants = emptyMap(),
                    activePartner = null,
                    activePartnerId = null,
                    selectedFolderTab = "all",
                    onSelectFolderTab = {},
                    searchQuery = "",
                    onSearchQueryChange = {},
                    partitionedRequests = PartitionedFriendRequests(),
                    crewLoadState = CrewLoadState.ERROR,
                    crewLoadError = "Offline mode active",
                    inFlightFriendRequestIds = emptySet(),
                    dmPermissions = "everyone",
                    privacySyncError = null,
                    storyGroups = emptyList(),
                    pendingCleanupCount = 0,
                    dmListState = rememberLazyListState(),
                    isTwoPaneSplit = false,
                    dissolvingConversationIds = remember { mutableStateListOf() },
                    snackbarHostState = remember { SnackbarHostState() },
                    onOpenBackgroundDialog = {},
                    onOpenFirestoreCloudChats = {},
                    onOpenStoryComposer = {},
                    onOpenStoryGroup = {},
                    onOpenLettersInbox = {},
                    onSelectPartnerForActions = {},
                    onRequestDeletePartner = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Offline mode active").assertIsDisplayed()
        composeRule.onNodeWithTag("dm_crew_error_retry_button")
            .performScrollTo()
            .assertIsDisplayed()
    }
}
