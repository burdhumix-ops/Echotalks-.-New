package co.znxdnd.echotalk

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.data.experience.ExperienceCoordinator
import co.znxdnd.echotalk.data.experience.SavedMoment
import co.znxdnd.echotalk.data.milestones.FriendMemoryNoteDto
import co.znxdnd.echotalk.data.milestones.FriendMilestoneProgress
import co.znxdnd.echotalk.data.milestones.FriendMilestoneSummary
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.components.profile.FriendMemoriesModalSheet
import co.znxdnd.echotalk.ui.screens.ProfileScreen
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabKind
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabsView
import co.znxdnd.echotalk.ui.screens.profile.SharedMediaItem
import co.znxdnd.echotalk.ui.screens.profile.TabContentState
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
@Config(sdk = [36], qualifiers = "w390dp-h844dp", application = EchoTalkApplication::class)
class ProfileV2MomentsAndMemoriesTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = RobolectricTestCleanup.createTestDispatcher()

    @Before
    fun setUp() {
        RobolectricTestCleanup.setUpDeterministicTest(testDispatcher)
    }

    @After
    fun tearDown() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        ExperienceCoordinator.getInstance(context).personalMomentsManager.clearAll()
        RobolectricTestCleanup.tearDownDeterministicTest(testDispatcher)
    }

    @Test
    fun friendMemoriesModalSheetRendersMemoriesAddsNoteAndOpensFeed() {
        val addedNotes = mutableListOf<String>()
        var openedFeedCount = 0
        val summary = FriendMilestoneSummary(
            friendId = "friend-1",
            progress = FriendMilestoneProgress(
                daysTogether = 42,
                friendsSinceFormatted = "Jan 10",
                currentMilestoneLabel = "1 Month",
                nextMilestoneLabel = "3 Months",
                daysUntilNextMilestone = 48
            ),
            memories = listOf(
                FriendMemoryNoteDto(
                    id = "mem-1",
                    friendId = "friend-1",
                    noteText = "Watched aurora rain together",
                    createdAt = "2026-04-02T10:00:00Z"
                )
            )
        )
        val localMoments = listOf(
            SavedMoment(
                id = "m-local-1",
                title = "Coffee Stop",
                snippet = "Shared iced matcha recipe",
                sourceLabel = "DM with Elena",
                targetUserId = "friend-1"
            )
        )

        composeRule.setContent {
            EchoTalkTheme {
                FriendMemoriesModalSheet(
                    friendName = "Elena",
                    milestoneSummary = summary,
                    localFriendMoments = localMoments,
                    isAddingMemory = false,
                    addErrorMessage = null,
                    onAddMemoryNote = { addedNotes.add(it) },
                    onOpenMomentsFeed = { openedFeedCount++ },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("friend_memories_sheet").assertIsDisplayed()
        composeRule.onNodeWithText("Watched aurora rain together").assertIsDisplayed()
        composeRule.onNodeWithText("Shared iced matcha recipe").assertIsDisplayed()

        composeRule.onNodeWithTag("friend_memories_add_input").performTextInput("Late night chess rematch")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("friend_memories_add_btn").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("Late night chess rematch"), addedNotes)

        composeRule.onNodeWithTag("friend_memories_open_moments_btn").performClick()
        composeRule.waitForIdle()
        assertEquals(1, openedFeedCount)
    }

    @Test
    fun profileTabsMomentsClickInvokesOnOpenMomentCallback() {
        var openedMoment: SharedMediaItem? = null
        val tabs = listOf(ProfileTabKind.PHOTOS, ProfileTabKind.MOMENTS, ProfileTabKind.MUSIC)
        val states = mapOf(
            ProfileTabKind.PHOTOS to TabContentState.Empty,
            ProfileTabKind.MOMENTS to TabContentState.Loaded(
                listOf(
                    SharedMediaItem(
                        id = "moment-42",
                        kind = "moments",
                        url = "",
                        title = "Lantern walk on Echo Hill"
                    )
                )
            ),
            ProfileTabKind.MUSIC to TabContentState.Empty
        )

        composeRule.setContent {
            EchoTalkTheme {
                Box(modifier = Modifier.width(390.dp).height(600.dp)) {
                    ProfileTabsView(
                        tabs = tabs,
                        initialTab = ProfileTabKind.MOMENTS,
                        isOwnProfile = true,
                        statesByTab = states,
                        onTabOpened = {},
                        onRetryTab = {},
                        onOpenPhoto = {},
                        onOpenLink = {},
                        onPlayAudio = {},
                        onOpenMoment = { openedMoment = it }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Lantern walk on Echo Hill").performClick()
        composeRule.waitForIdle()

        assertEquals("moment-42", openedMoment?.id)
    }

    @Test
    fun profileScreenSavedMomentsSupportsFeedOpenDirectMomentOpenAndUndoRemoval() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val coordinator = ExperienceCoordinator.getInstance(context)
        coordinator.personalMomentsManager.clearAll()
        val moment = coordinator.personalMomentsManager.saveCustomReflection(
            title = "Quiet Morning",
            note = "Tea on the balcony before work"
        )!!

        val repo = EchoTalkRepository.getInstance()
        repo.loadDemoFixturesForTesting("u-profile-moments")
        repo.setCurrentUser(
            User(
                id = "u-profile-moments",
                name = "Zavier",
                handle = "@zavier",
                bio = "Building EchoTalk"
            )
        )

        val openedMoments = mutableListOf<String?>()
        var profileListState: androidx.compose.foundation.lazy.LazyListState? = null

        composeRule.setContent {
            EchoTalkTheme {
                val state = androidx.compose.foundation.lazy.rememberLazyListState()
                profileListState = state
                Box(modifier = Modifier.width(390.dp).height(844.dp)) {
                    ProfileScreen(
                        repository = repo,
                        listState = state,
                        onOpenVault = {},
                        onOpenSoundscapes = {},
                        onTriggerBackdoor = {},
                        onOpenMoments = { openedMoments.add(it) }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            kotlinx.coroutines.runBlocking {
                profileListState?.scrollToItem(11)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("profile_saved_moments_card").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_open_moments_feed_btn").performClick()
        composeRule.waitForIdle()
        assertTrue(openedMoments.contains(null))

        composeRule.onNodeWithTag("saved_moment_row_${moment.id}").performClick()
        composeRule.waitForIdle()
        assertTrue(openedMoments.contains(moment.id))

        composeRule.onNodeWithTag("remove_saved_moment_${moment.id}").performClick()
        composeRule.waitForIdle()
        assertFalse(coordinator.personalMomentsManager.savedMoments.value.any { it.id == moment.id })

        composeRule.onNodeWithText("Undo").performClick()
        composeRule.waitForIdle()
        assertTrue(coordinator.personalMomentsManager.savedMoments.value.any { it.id == moment.id })
    }
}
