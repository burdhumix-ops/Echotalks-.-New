package co.znxdnd.echotalk

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.data.arcade.ArcadeMatchRecord
import co.znxdnd.echotalk.data.arcade.ArcadePlayerStats
import co.znxdnd.echotalk.data.personalization.AnimationLevel
import co.znxdnd.echotalk.data.personalization.CornerRadiusPreset
import co.znxdnd.echotalk.data.personalization.CuratedFont
import co.znxdnd.echotalk.data.personalization.CustomThemeContrastRules
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import co.znxdnd.echotalk.data.personalization.ThemePresetCatalog
import co.znxdnd.echotalk.data.personalization.UiDensity
import co.znxdnd.echotalk.data.remote.SyncedPersonalizationDoc
import co.znxdnd.echotalk.data.remote.UserProgressFirestoreSync
import co.znxdnd.echotalk.navigation.custom.EchoNavBar
import co.znxdnd.echotalk.navigation.custom.NavBarStyle
import co.znxdnd.echotalk.navigation.custom.NavIconCatalog
import co.znxdnd.echotalk.navigation.custom.NavItemPref
import co.znxdnd.echotalk.navigation.custom.NavLabelMode
import co.znxdnd.echotalk.navigation.custom.NavLayoutPref
import co.znxdnd.echotalk.navigation.custom.NavRules
import co.znxdnd.echotalk.navigation.custom.NavSize
import co.znxdnd.echotalk.ui.components.NavTab
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import com.google.firebase.firestore.FieldValue
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp")
class ThemeAndBarPersonalizationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        PersonalizationManager.resetForTesting()
    }

    @Test
    fun allStarterPresetsPassWcagAaContrast() {
        val presets = ThemePresetCatalog.starterPresets
        assertEquals(6, presets.size)
        presets.forEach { preset ->
            val result = CustomThemeContrastRules.validateWcagAa(preset.colors)
            assertTrue(
                "Preset '${preset.name}' failed WCAG AA contrast: ${result.failures}",
                result.isPassing
            )
            assertNotNull(ThemePresetCatalog.findById(preset.id))
        }
    }

    @Test
    fun applyStarterPresetSavesAndRespectsLimitAndRoundTripsSyncDoc() {
        val manager = PersonalizationManager.getInstance(context)
        val initialCount = manager.config.value.customThemes.size
        assertEquals(2, initialCount)

        // Apply one preset; free limit must allow or gracefully return false if capped at 2.
        val limit = manager.currentCustomThemeLimit()
        val applied = manager.applyStarterPreset("preset_arctic_quartz")
        if (limit > initialCount) {
            assertTrue(applied)
            assertEquals("preset_arctic_quartz", manager.config.value.activeCustomThemeId)
        } else {
            assertFalse(applied)
            assertEquals(initialCount, manager.config.value.customThemes.size)
        }

        // Unknown preset always fails.
        assertFalse(manager.applyStarterPreset("preset_does_not_exist"))

        // SyncedPersonalizationDoc round-trip preserves display settings.
        val incoming = SyncedPersonalizationDoc(
            userId = "user_alpha",
            activeCustomThemeId = manager.config.value.customThemes.first().id,
            activeCuratedFontId = CuratedFont.INTER.id,
            densityId = UiDensity.COMPACT.id,
            cornerRadiusId = CornerRadiusPreset.PILL.id,
            animationLevelId = AnimationLevel.SUBTLE.id
        )
        manager.applySyncedPersonalizationDoc(incoming)
        val exported = manager.toSyncedPersonalizationDoc("user_alpha")
        assertEquals("user_alpha", exported.userId)
        assertEquals(incoming.activeCustomThemeId, exported.activeCustomThemeId)
        assertEquals(CuratedFont.INTER.id, exported.activeCuratedFontId)
        assertEquals(UiDensity.COMPACT.id, exported.densityId)
        assertEquals(CornerRadiusPreset.PILL.id, exported.cornerRadiusId)
        assertEquals(AnimationLevel.SUBTLE.id, exported.animationLevelId)
    }

    @Test
    fun navRulesPreserveStyleAndLabelModeAndLegacyJsonDeserializes() {
        val legacyJson = """{"size":"LARGE","items":[{"id":"profile","visible":true},{"id":"dms","visible":true},{"id":"settings","visible":false}]}"""
        val decoded = Json.decodeFromString<NavLayoutPref>(legacyJson)
        assertEquals(NavBarStyle.DOCKED, decoded.navBarStyle())
        assertEquals(NavLabelMode.AUTO, decoded.navLabelMode())

        val normalized = NavRules.normalize(
            saved = decoded,
            availableIds = listOf("profile", "dms", "discover", "settings"),
            defaults = listOf("profile", "dms", "settings")
        )
        assertTrue(normalized.items.first { it.id == NavRules.SETTINGS_ID }.visible)
        assertEquals(NavBarStyle.DOCKED, normalized.navBarStyle())
        assertEquals(NavLabelMode.AUTO, normalized.navLabelMode())

        val styled = NavRules.setLabelMode(
            NavRules.setStyle(normalized, NavBarStyle.FLOATING),
            NavLabelMode.SELECTED_ONLY
        )
        assertEquals(NavBarStyle.FLOATING, styled.navBarStyle())
        assertEquals(NavLabelMode.SELECTED_ONLY, styled.navLabelMode())
        assertTrue(styled.shouldShowLabel(selected = true))
        assertFalse(styled.shouldShowLabel(selected = false))

        val reNormalized = NavRules.normalize(
            saved = styled,
            availableIds = listOf("profile", "dms", "discover", "settings"),
            defaults = listOf("profile", "dms", "settings")
        )
        assertEquals(NavBarStyle.FLOATING, reNormalized.navBarStyle())
        assertEquals(NavLabelMode.SELECTED_ONLY, reNormalized.navLabelMode())

        assertFalse(styled.copy(labelMode = NavLabelMode.HIDDEN.name).shouldShowLabel(selected = true))
        assertTrue(styled.copy(size = NavSize.SMALL.name, labelMode = NavLabelMode.ALWAYS.name).shouldShowLabel(selected = false))
        assertFalse(styled.copy(size = NavSize.SMALL.name, labelMode = NavLabelMode.AUTO.name).shouldShowLabel(selected = true))
    }

    @Test
    fun echoNavBarRendersFloatingSelectedOnlyWithThreeSlotsAndKeepsSettings() {
        val specs = NavIconCatalog.specs(NavTab.allTabs)
        val layout = NavLayoutPref(
            size = NavSize.MEDIUM.name,
            style = NavBarStyle.FLOATING.name,
            labelMode = NavLabelMode.SELECTED_ONLY.name,
            items = listOf(
                NavItemPref("profile", visible = true),
                NavItemPref("dms", visible = true),
                NavItemPref("settings", visible = true),
                NavItemPref("rooms", visible = false)
            )
        )

        composeRule.setContent {
            EchoTalkTheme {
                Box(modifier = Modifier.width(360.dp)) {
                    EchoNavBar(
                        layout = layout,
                        specs = specs,
                        selectedId = "settings",
                        onSelect = {},
                        onMore = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("echo_nav_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_item_settings").assertIsDisplayed()
        // Only selected tab shows its label in SELECTED_ONLY mode.
        composeRule.onNodeWithText(specs.getValue("settings").label).assertIsDisplayed()
        composeRule.onNodeWithText(specs.getValue("profile").label).assertDoesNotExist()
        // Window scrolled so profile (index 0) is outside the 3-slot viewport while settings is visible.
        val slotWidth = composeRule.onNodeWithTag("nav_item_settings")
            .getUnclippedBoundsInRoot().width
        // 360dp minus 24dp outer horizontal padding = 336dp / 3 = 112dp per slot.
        assertEquals(112f, slotWidth.value, 3f)
    }

    @Test
    fun firestoreSyncPayloadsHaveExactKeysClampBoundsAndMergeArcadeStats() {
        val layout = NavLayoutPref(
            size = NavSize.LARGE.name,
            style = NavBarStyle.OUTLINED.name,
            labelMode = NavLabelMode.ALWAYS.name,
            items = listOf(
                NavItemPref("profile", visible = true, iconKey = "filled"),
                NavItemPref("settings", visible = true, iconKey = "outlined")
            )
        )
        val navPayload = UserProgressFirestoreSync.buildNavLayoutPayload("u1", layout)
        assertEquals(
            setOf("userId", "size", "style", "labelMode", "itemIds", "visibleIds", "iconKeys", "updatedAt"),
            navPayload.keys
        )
        assertFalse(navPayload.containsKey("id"))
        assertEquals(FieldValue.serverTimestamp(), navPayload["updatedAt"])
        assertEquals("OUTLINED", navPayload["style"])
        assertEquals("ALWAYS", navPayload["labelMode"])

        val extremeStats = ArcadePlayerStats(
            gamesPlayed = -5,
            wins = 2_000_000,
            losses = 0,
            draws = 0,
            currentStreak = 150_000,
            bestStreak = 150_000,
            eloRating = 100
        )
        val statsPayload = UserProgressFirestoreSync.buildArcadeStatsPayload("u1", extremeStats)
        assertEquals(
            setOf("userId", "gamesPlayed", "wins", "losses", "draws", "currentStreak", "bestStreak", "eloRating", "updatedAt"),
            statsPayload.keys
        )
        assertEquals(0, statsPayload["gamesPlayed"])
        assertEquals(1_000_000, statsPayload["wins"])
        assertEquals(100_000, statsPayload["currentStreak"])
        assertEquals(600, statsPayload["eloRating"])
        assertEquals(FieldValue.serverTimestamp(), statsPayload["updatedAt"])

        val prefDoc = SyncedPersonalizationDoc(
            userId = "u1",
            activeCustomThemeId = "t".repeat(120),
            activeCuratedFontId = "system_default",
            densityId = "standard",
            cornerRadiusId = "rounded",
            animationLevelId = "normal"
        )
        val prefPayload = UserProgressFirestoreSync.buildPersonalizationPayload("u1", prefDoc)
        assertEquals(
            setOf("userId", "activeCustomThemeId", "activeCuratedFontId", "densityId", "cornerRadiusId", "animationLevelId", "updatedAt"),
            prefPayload.keys
        )
        assertEquals(80, (prefPayload["activeCustomThemeId"] as String).length)
        assertEquals(FieldValue.serverTimestamp(), prefPayload["updatedAt"])

        val localMatch = ArcadeMatchRecord(
            id = "m1",
            gameId = "connect4",
            gameTitle = "Connect 4",
            opponentName = "EchoBot",
            outcome = "win",
            eloDelta = 15,
            timestampMillis = 100L
        )
        val local = ArcadePlayerStats(gamesPlayed = 3, wins = 2, bestStreak = 2, recentMatches = listOf(localMatch))
        val remoteNewer = ArcadePlayerStats(gamesPlayed = 10, wins = 7, bestStreak = 5, eloRating = 1350)
        val merged = UserProgressFirestoreSync.mergeArcadeStats(local, remoteNewer)
        assertEquals(10, merged.gamesPlayed)
        assertEquals(1350, merged.eloRating)
        assertEquals(listOf(localMatch), merged.recentMatches)

        val remoteSameGamesHigherStreak = ArcadePlayerStats(gamesPlayed = 3, wins = 2, bestStreak = 4)
        val mergedStreak = UserProgressFirestoreSync.mergeArcadeStats(local, remoteSameGamesHigherStreak)
        assertEquals(4, mergedStreak.bestStreak)
    }
}
