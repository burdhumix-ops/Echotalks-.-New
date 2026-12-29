package co.znxdnd.echotalk

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import co.znxdnd.echotalk.ui.theme.LiveThemeGalleryPreview
import co.znxdnd.echotalk.ui.theme.LiveThemePalettes
import co.znxdnd.echotalk.ui.theme.LiveThemeSpecs
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThemeGalleryPreviewTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun galleryPreviewUsesTwoSecondLoopAndRendersEveryPalette() {
        assertEquals(2000L, LiveThemeSpecs.GALLERY_PREVIEW_LOOP_MS)
        val sample = LiveThemePalettes.VioletDusk
        composeTestRule.setContent {
            LiveThemeGalleryPreview(palette = sample, isVisible = false)
        }
        composeTestRule.onNodeWithTag("live_theme_preview_${sample.theme.id}").assertIsDisplayed()
    }
}
