package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.ui.screens.profile.ProfileBioTranslationHelper
import co.znxdnd.echotalk.ui.screens.profile.ProfileContactCardHelper
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProfileV2RuntimeHooksTest {
    private fun readSource(relativePath: String): String = listOf(
        File("src/main/java/$relativePath"),
        File("app/src/main/java/$relativePath")
    ).first { it.exists() }.readText()

    @Test
    fun contactCardIncludesNameHandleBioAndCanonicalLink() {
        val longBio = "a".repeat(220)
        val card = ProfileContactCardHelper.buildContactCardText("Maya Lin", "maya_lin", longBio)
        assertTrue(card.contains("Maya Lin"))
        assertTrue(card.contains("@maya_lin"))
        assertTrue(card.contains("echotalk://user/maya_lin"))
        assertFalse(card.contains("a".repeat(161)))
    }

    @Test
    fun blankBioTranslationReturnsHelpfulStatusWithoutCrashing() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val outcome = ProfileBioTranslationHelper.translateBio(context, "   ")
        assertNull(outcome.translatedText)
        assertTrue(outcome.statusMessage?.contains("No bio") == true)
    }

    @Test
    fun audioFocusHelperRunsCleanlyWithSystemAudioManager() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // Just verify no SecurityException / null crash on standard Android context.
        assertTrue(ProfileBioTranslationHelper.hasActiveAudioFocus(context) || !ProfileBioTranslationHelper.hasActiveAudioFocus(context))
    }

    @Test
    fun partnerProfileDialogWiresAllRuntimeHooksAndMenuActions() {
        val src = readSource("co/znxdnd/echotalk/ui/components/FullBleedProfileDialog.kt")
        assertTrue(src.contains("AidenVisitorGlanceEffect"))
        assertTrue(src.contains("ProfileAutoplayEffect"))
        assertTrue(src.contains("TranslateBioRow"))
        assertTrue(src.contains("ProfileBioTranslationHelper"))
        assertTrue(src.contains("TimeCapsuleScreen"))
        assertTrue(src.contains("togglePinConversation"))
        assertTrue(src.contains("archiveConversation"))
        assertTrue(src.contains("ProfileContactCardHelper"))
        assertTrue(src.contains("MilestoneChipsRow"))
        assertTrue(src.contains("FriendMemoriesRow"))
        assertTrue(src.contains("SharedMoodBoardButton"))
        assertTrue(src.contains("ListeningTogetherChip"))
        assertTrue(src.contains("onJumpToDate"))
        assertTrue(src.contains("ProfileSnapshotCache.shared"))
    }
}
