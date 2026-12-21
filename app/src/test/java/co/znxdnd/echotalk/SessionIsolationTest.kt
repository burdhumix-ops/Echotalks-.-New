package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.auth.SessionIsolationCoordinator
import co.znxdnd.echotalk.auth.SessionOwnerStore
import co.znxdnd.echotalk.companion.controller.LivingCompanionController
import co.znxdnd.echotalk.companion.model.CompanionAppEvent
import co.znxdnd.echotalk.data.discover.DiscoverRepository
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.notifications.NotificationRepository
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.repository.SessionMode
import co.znxdnd.echotalk.media.MusicPlaybackManager
import kotlinx.coroutines.runBlocking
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
@Config(sdk = [36])
class SessionIsolationTest {

    private val testDispatcher = RobolectricTestCleanup.createTestDispatcher()
    private lateinit var context: Context

    @Before
    fun setUp() {
        RobolectricTestCleanup.setUpDeterministicTest(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        SessionOwnerStore(context).clear()
    }

    @After
    fun tearDown() {
        SessionOwnerStore(context).clear()
        RobolectricTestCleanup.tearDownDeterministicTest(testDispatcher)
    }

    @Test
    fun switchAccountDetection_identifiesCrossAccountOnly() {
        assertFalse(SessionIsolationCoordinator.isNewAccountSwitch(null, "user-a"))
        assertFalse(SessionIsolationCoordinator.isNewAccountSwitch("", "user-a"))
        assertFalse(SessionIsolationCoordinator.isNewAccountSwitch("user-a", "user-a"))
        assertFalse(SessionIsolationCoordinator.isNewAccountSwitch("user-a", ""))
        assertTrue(SessionIsolationCoordinator.isNewAccountSwitch("user-a", "user-b"))
    }

    @Test
    fun prepareForAccountSession_switchingAccountWipesPreviousUserCachesDraftsMusicAndCompanion() {
        runBlocking {
            val repo = EchoTalkRepository.getInstance()
            val pm = PersonalizationManager.getInstance(context)
            val music = MusicPlaybackManager.getInstance()
            val companion = LivingCompanionController.getInstance(context)

            val accountA = User(id = "acct-a", name = "Account Alpha", isFriend = false)
            val friendOfA = User(id = "friend-a", name = "Alpha Friend", isFriend = true, friendStatus = "accepted")
            repo.activateAuthenticatedSessionSuspend(accountA.id, accountA)
            SessionOwnerStore(context).setActiveOwnerUid(accountA.id)

            // Populate account A state across drafts, personalization, companion, music
            pm.saveDmDraft("friend-a", "Secret draft for alpha")
            pm.recordDiscoverSearch("guitarist")
            pm.recordDmSearch("alpha friend")
            assertEquals("Secret draft for alpha", pm.getDmDraft("friend-a"))

            companion.onAppEvent(CompanionAppEvent.MessageFailed("Private failure note"))
            music.resetForSessionEnd()

            // Switch directly to account B
            SessionIsolationCoordinator.prepareForAccountSession(context, "acct-b")
            repo.activateAuthenticatedSessionSuspend("acct-b", User(id = "acct-b", name = "Account Beta"))

            assertEquals("acct-b", SessionOwnerStore(context).getActiveOwnerUid())
            assertEquals("acct-b", repo.resolveCanonicalAccountId())
            assertEquals(SessionMode.AUTHENTICATED, repo.sessionMode.value)
            assertEquals("Account Beta", repo.currentUser.value.name)
            assertTrue(repo.users.value.isEmpty())
            assertTrue(repo.dms.value.isEmpty())
            assertTrue(repo.rooms.value.isEmpty())
            assertEquals("", pm.getDmDraft("friend-a"))
            assertTrue(pm.config.value.recentDiscoverSearches.isEmpty())
            assertTrue(pm.config.value.recentDmSearches.isEmpty())
            assertNull(DiscoverRepository.getInstance().getCachedDeck())
            assertTrue(NotificationRepository.getInstance().notifications.value.isEmpty())
            assertEquals(0, NotificationRepository.getInstance().unreadTotal.value)
            assertNull(music.playbackState.value.activeTrack)
            assertNull(companion.uiState.value.statusCaption)
            assertFalse(repo.users.value.any { it.id == friendOfA.id })
        }
    }

    @Test
    fun prepareForAccountSession_sameAccountRetainsLocalDrafts() {
        runBlocking {
            val pm = PersonalizationManager.getInstance(context)
            SessionOwnerStore(context).setActiveOwnerUid("acct-same")
            EchoTalkRepository.getInstance().activateAuthenticatedSessionSuspend(
                "acct-same",
                User(id = "acct-same", name = "Same User")
            )
            pm.saveDmDraft("partner-1", "Keep this draft")

            SessionIsolationCoordinator.prepareForAccountSession(context, "acct-same")

            assertEquals("acct-same", SessionOwnerStore(context).getActiveOwnerUid())
            assertEquals("Keep this draft", pm.getDmDraft("partner-1"))
        }
    }
}
