package co.znxdnd.echotalk

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.ui.screens.profile.OwnProfileHeaderRow
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestDispatcher
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CopyUsernameTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var testDispatcher: TestDispatcher

    @Before
    fun setUp() {
        testDispatcher = RobolectricTestCleanup.createTestDispatcher()
        RobolectricTestCleanup.setUpDeterministicTest(testDispatcher)
    }

    @After
    fun tearDown() {
        RobolectricTestCleanup.tearDownDeterministicTest(testDispatcher)
    }

    private fun readProfileSources(): String {
        val candidates = listOf(
            "src/main/java/co/znxdnd/echotalk/ui/screens/ProfileScreen.kt",
            "app/src/main/java/co/znxdnd/echotalk/ui/screens/ProfileScreen.kt",
            "src/main/java/co/znxdnd/echotalk/ui/screens/profile/OwnProfileMainCard.kt",
            "app/src/main/java/co/znxdnd/echotalk/ui/screens/profile/OwnProfileMainCard.kt"
        )
        return candidates.map { File(it) }
            .filter { it.exists() }
            .joinToString("\n") { it.readText() }
    }

    @Test
    fun profileCopiesHandleWithHapticTick() {
        val src = readProfileSources()
        assertTrue("Expected profile_copy_handle_button in ProfileScreen or OwnProfileMainCard", src.contains("profile_copy_handle_button"))
        assertTrue("Expected EchoHaptics.tick in ProfileScreen or OwnProfileMainCard", src.contains("EchoHaptics.tick"))
        assertTrue("Expected clipboardManager.setText in ProfileScreen or OwnProfileMainCard", src.contains("clipboardManager.setText"))
    }

    @Test
    fun tappingCopyHandleWritesExactHandleToAndroidClipboard() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val expectedHandle = "@aria_smoke_4d"

        composeRule.setContent {
            EchoTalkTheme {
                OwnProfileHeaderRow(
                    handle = expectedHandle,
                    onOpenQrScanner = {},
                    onOpenVisibilitySheet = {},
                    onOpenShareSheet = {}
                )
            }
        }
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)

        composeRule.onNodeWithTag("profile_copy_handle_button")
            .assertIsDisplayed()
            .performClick()
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)

        val clip = clipboard.primaryClip
        assertNotNull("Clipboard clip must be populated after tapping copy handle", clip)
        assertTrue("Clipboard clip must have at least one item", (clip?.itemCount ?: 0) >= 1)
        assertEquals(expectedHandle, clip?.getItemAt(0)?.text?.toString())
    }
}
