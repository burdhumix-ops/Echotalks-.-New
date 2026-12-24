package co.znxdnd.echotalk

import android.content.Context
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.data.experience.ExperienceFeatureRules
import co.znxdnd.echotalk.data.experience.ExperiencePart4Store
import co.znxdnd.echotalk.data.experience.MessageMoodTag
import co.znxdnd.echotalk.data.experience.MoodBoardItem
import co.znxdnd.echotalk.data.experience.Part4ToggleKeys
import co.znxdnd.echotalk.data.experience.ReplyLaterEntry
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.ui.theme.AccessibilityThemeHelper
import co.znxdnd.echotalk.utils.MoodBoardBitmapExporter
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Part4ExperienceCalmTests {

    private fun resolveSourceFile(relativePath: String): File {
        return File(relativePath).takeIf { it.exists() } ?: File("app/$relativePath")
    }

    @Before
    fun setUp() {
        ExperiencePart4Store.resetForTests()
    }

    @After
    fun tearDown() {
        ExperiencePart4Store.resetForTests()
    }

    @Test
    fun allSection12OptInFeaturesDefaultOffOnFreshInstall() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val store = ExperiencePart4Store.getInstance(context)
        assertEquals(10, Part4ToggleKeys.allMeta.size)
        Part4ToggleKeys.allMeta.forEach { meta ->
            assertFalse("Expected ${meta.key} to default OFF", store.isEnabled(meta.key))
        }
    }

    @Test
    fun friendshipWeatherAndWeeklyPulseAreStrictWordOnlySummaries() {
        assertEquals("Warm lately", ExperienceFeatureRules.friendshipWeatherLabel("warm"))
        val pulse = ExperiencePart4Store.buildWeeklyFriendshipPulse(listOf("Maya", "Liam"), 16)
        assertFalse("Weekly pulse must contain no digits: $pulse", pulse.any { it.isDigit() })
        assertTrue(pulse.contains("Maya"))
        assertTrue(pulse.contains("Liam"))

        val away = ExperiencePart4Store.buildWhileYouWereAway(listOf("Maya", "Liam"))
        assertNotNull(away)
        assertNull(ExperiencePart4Store.buildWhileYouWereAway(emptyList()))
        assertTrue(ExperiencePart4Store.buildPrivateAnniversaryText("Maya").contains("only visible between"))
    }

    @Test
    fun moodTagsAndReplyLaterAndQuietHoursAndDateRewindWork() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val store = ExperiencePart4Store.getInstance(context)

        store.setMoodTag("msg_1", MessageMoodTag.GRATEFUL)
        assertEquals(MessageMoodTag.GRATEFUL, store.moodTags.value["msg_1"])
        store.setMoodTag("msg_1", null)
        assertNull(store.moodTags.value["msg_1"])

        store.addReplyLater(ReplyLaterEntry("p1", "Maya", "msg_1", "Call later", 1000L))
        assertEquals(1, store.replyLaterItems.value.size)
        store.removeReplyLater("msg_1")
        assertTrue(store.replyLaterItems.value.isEmpty())

        assertTrue(ExperiencePart4Store.isWithinQuietHours(23))
        assertTrue(ExperiencePart4Store.isWithinQuietHours(5))
        assertFalse(ExperiencePart4Store.isWithinQuietHours(14))

        val anchors = ExperiencePart4Store.computeDateAnchors(
            listOf(
                ChatMessage(id = "a1", timestampMillis = 1_700_000_000_000L),
                ChatMessage(id = "a2", timestampMillis = 1_700_000_050_000L),
                ChatMessage(id = "a3", timestampMillis = 1_700_100_000_000L)
            )
        )
        assertEquals(2, anchors.size)
        assertEquals("a1", anchors[0].firstMessageId)
        assertEquals("a3", anchors[1].firstMessageId)
    }

    @Test
    fun moodBoardPrivacySubtitleExportAndSharedPlaylistRetryTargetPresent() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val pngFile = MoodBoardBitmapExporter.exportMoodBoardToPngFile(
            context = context,
            friendName = "Maya",
            items = listOf(MoodBoardItem(id = "mb1", kind = "note", textValue = "Tea break", isMine = true))
        )
        assertTrue(pngFile.exists() && pngFile.length() > 0L)
        val shareIntent = MoodBoardBitmapExporter.createShareIntent(context, pngFile, "Maya")
        assertEquals("image/png", shareIntent.type)
        pngFile.delete()

        val boardSrc = resolveSourceFile("src/main/java/co/znxdnd/echotalk/ui/screens/experience/MoodBoardScreen.kt").readText()
        assertTrue(boardSrc.contains("Private board • Between you and"))
        val playlistSrc = resolveSourceFile("src/main/java/co/znxdnd/echotalk/ui/screens/experience/SharedPlaylistScreen.kt").readText()
        assertTrue(playlistSrc.contains("shared_playlist_retry_btn"))
    }

    @Test
    fun highContrastAccessibilityEnforcesWcagAaaContrastAndTextScale() {
        val darkScheme = AccessibilityThemeHelper.applyHighContrastScheme(darkColorScheme(), isDark = true)
        val lightScheme = AccessibilityThemeHelper.applyHighContrastScheme(lightColorScheme(), isDark = false)

        assertTrue(AccessibilityThemeHelper.contrastRatio(darkScheme.onBackground, darkScheme.background) >= 7.0f)
        assertTrue(AccessibilityThemeHelper.contrastRatio(darkScheme.onPrimary, darkScheme.primary) >= 7.0f)
        assertTrue(AccessibilityThemeHelper.contrastRatio(lightScheme.onBackground, lightScheme.background) >= 7.0f)
        assertTrue(AccessibilityThemeHelper.contrastRatio(lightScheme.onPrimary, lightScheme.primary) >= 7.0f)
        assertEquals(1.25f, AccessibilityThemeHelper.effectiveTextScale(1.0f, true), 0.01f)
    }
}
