package co.znxdnd.echotalk

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.security.AppLockManager
import co.znxdnd.echotalk.ui.components.chat.InAppBrowser
import co.znxdnd.echotalk.ui.components.chat.safeHttpsBrowserUrlOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SecurityPolicyAccessibilityPart5Test {

    @get:Rule
    val composeRule = createComposeRule()

    private fun appContext(): Context = ApplicationProvider.getApplicationContext()

    private fun loadProjectFile(rel: String): File? =
        listOf(File(rel), File("app/$rel")).firstOrNull { it.exists() }

    @After
    fun tearDown() {
        AppLockManager.getInstance(appContext()).resetForTesting()
    }

    @Test
    fun inAppBrowserUrlFilterAcceptsOnlyHttpsWithHost() {
        assertEquals("https://example.org/help?ref=1", safeHttpsBrowserUrlOrNull(" https://example.org/help?ref=1 "))
        assertNull(safeHttpsBrowserUrlOrNull("javascript:alert(1)"))
        assertNull(safeHttpsBrowserUrlOrNull("file:///etc/passwd"))
        assertNull(safeHttpsBrowserUrlOrNull("content://com.example.provider/secret"))
        assertNull(safeHttpsBrowserUrlOrNull("http://example.org/insecure"))
        assertNull(safeHttpsBrowserUrlOrNull("https://user:pass@example.org/phish"))
        assertNull(safeHttpsBrowserUrlOrNull(""))
        assertNull(safeHttpsBrowserUrlOrNull("https://"))
    }

    @Test
    fun inAppBrowserRendersSafeFallbackForUnsafeUrls() {
        composeRule.setContent {
            MaterialTheme {
                InAppBrowser(url = "javascript:alert(1)", onClose = {})
            }
        }
        composeRule.onNodeWithTag("in_app_browser_blocked").assertIsDisplayed()
        composeRule.onNodeWithText("Blocked link").assertIsDisplayed()
        composeRule.onNodeWithText("This link cannot be opened").assertIsDisplayed()
    }

    @Test
    fun appLockStoresOnlySaltedDigestAndEnforcesLockout() {
        val ctx = appContext()
        val manager = AppLockManager.getInstance(ctx)
        manager.resetForTesting()

        assertTrue(manager.setPin("2580"))
        val rawPrefs = ctx.getSharedPreferences("echotalk_applock_prefs", Context.MODE_PRIVATE).all
        val serializedValues = rawPrefs.values.joinToString("|") { it?.toString().orEmpty() }
        assertFalse("Raw PIN must never be stored in preferences", serializedValues.contains("2580"))

        manager.lockNow()
        assertTrue(manager.isLocked.value)

        val now = 1_700_000_000_000L
        for (attempt in 1 until AppLockManager.MAX_ATTEMPTS_BEFORE_COOLDOWN) {
            val res = manager.verifyPin("0000", nowMs = now + attempt)
            assertTrue(res is AppLockManager.PinVerifyResult.WrongPin)
        }
        val lockedOut = manager.verifyPin("0000", nowMs = now + 100L)
        assertTrue(lockedOut is AppLockManager.PinVerifyResult.LockedOut)

        // Even right PIN cannot bypass active cooldown
        val blockedEvenWithRightPin = manager.verifyPin("2580", nowMs = now + 500L)
        assertTrue(blockedEvenWithRightPin is AppLockManager.PinVerifyResult.LockedOut)

        // Unlocks once cooldown expires
        val unlocked = manager.verifyPin("2580", nowMs = now + 100L + AppLockManager.COOLDOWN_MS + 1L)
        assertEquals(AppLockManager.PinVerifyResult.Success, unlocked)
        assertFalse(manager.isLocked.value)
    }

    @Test
    fun manifestAndBackupRulesEnforcePlayPolicyAndPrivacy() {
        val ctx = appContext()
        val pm = ctx.packageManager
        val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(
                ctx.packageName,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(ctx.packageName, PackageManager.GET_PERMISSIONS)
        }
        val permissions = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertFalse(permissions.contains("android.permission.READ_EXTERNAL_STORAGE"))
        assertFalse(permissions.contains("android.permission.READ_MEDIA_IMAGES"))
        assertFalse(permissions.contains("android.permission.READ_MEDIA_VIDEO"))

        val appName = ctx.getString(R.string.app_name)
        assertTrue("App title must stay concise (<= 30 chars)", appName.length <= 30)

        loadProjectFile("src/main/res/xml/data_extraction_rules.xml")?.readText()?.let { rules ->
            assertTrue(rules.contains("echotalk_applock_prefs.xml"))
            assertTrue(rules.contains("echotalk_session_owner.xml"))
            assertTrue(rules.contains("echotalk_email_link_auth.xml"))
        }
        loadProjectFile("src/main/res/xml/backup_rules.xml")?.readText()?.let { rules ->
            assertTrue(rules.contains("echotalk_applock_prefs.xml"))
            assertTrue(rules.contains("echotalk_session_owner.xml"))
            assertTrue(rules.contains("echotalk_email_link_auth.xml"))
        }
    }

    @Test
    fun auditedInteractiveTargetsMeetMinimum48dp() {
        val targets = listOf(
            "src/main/java/co/znxdnd/echotalk/ui/components/ChessOnlineArena.kt",
            "src/main/java/co/znxdnd/echotalk/ui/components/IosChatComponents.kt",
            "src/main/java/co/znxdnd/echotalk/ui/components/PublicGroupChatTimeline.kt",
            "src/main/java/co/znxdnd/echotalk/ui/screens/ChatScreen.kt"
        )
        val undersizedIconBtnRegex = Regex("""IconButton\([^)]*Modifier\.size\(\s*(?:[1-3]?\d|4[0-7])\.dp""")
        targets.forEach { rel ->
            val src = loadProjectFile(rel)?.readText() ?: return@forEach
            assertFalse("Undersized IconButton remains in $rel", undersizedIconBtnRegex.containsMatchIn(src))
        }
        loadProjectFile("src/main/java/co/znxdnd/echotalk/ui/components/EchoGlassTopBar.kt")?.readText()?.let { src ->
            assertTrue(src.contains(".minimumInteractiveComponentSize()"))
        }
    }
}
