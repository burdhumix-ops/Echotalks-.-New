package co.znxdnd.echotalk

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = EchoTalkApplication::class)
class StringResourceTest {

    @Test
    fun allPart5UserFacingStringResourcesResolveNonBlankAndFormatted() {
        val res = ApplicationProvider.getApplicationContext<EchoTalkApplication>().resources
        val requiredIds = listOf(
            R.string.app_name,
            R.string.offline_banner_message,
            R.string.offline_banner_reconnecting,
            R.string.offline_retry,
            R.string.offline_syncing,
            R.string.search_empty_results,
            R.string.search_empty_category,
            R.string.search_clear_query,
            R.string.permission_continue,
            R.string.permission_not_now,
            R.string.permission_notif_title,
            R.string.permission_notif_body,
            R.string.permission_mic_title,
            R.string.permission_mic_body,
            R.string.permission_camera_title,
            R.string.permission_camera_body,
            R.string.diagnostics_include_label,
            R.string.diagnostics_recent_crash,
            R.string.diagnostics_none_recorded,
            R.string.storage_clear_cache_action,
            R.string.validation_display_name_empty,
            R.string.undo_action
        )
        requiredIds.forEach { id ->
            val value = res.getString(id)
            assertTrue("Expected non-blank string for id=$id", value.isNotBlank())
        }
        val formatted = res.getString(R.string.storage_cache_cleared, "1.2 MB")
        assertTrue(formatted.contains("1.2 MB"))
    }
}
