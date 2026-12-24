package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.translation.ChatTranslationPreferences
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TranslateRegressionTest {
    @Test
    fun preservesPerChatTranslationToggleFromPart4() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ChatTranslationPreferences.setEnabled(ctx, accountId = "u-1", conversationId = "c-1", enabled = false)
        assertFalse(ChatTranslationPreferences.isEnabled(ctx, accountId = "u-1", conversationId = "c-1"))
        ChatTranslationPreferences.setEnabled(ctx, accountId = "u-1", conversationId = "c-1", enabled = true)
        assertTrue(ChatTranslationPreferences.isEnabled(ctx, accountId = "u-1", conversationId = "c-1"))
    }
}
