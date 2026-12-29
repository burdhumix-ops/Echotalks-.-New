package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.companion.ruby.RubyPrefsStore
import co.znxdnd.echotalk.companion.ruby.RubySettings
import co.znxdnd.echotalk.companion.ruby.RubySpec
import co.znxdnd.echotalk.companion.ruby.RubyState
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RubyNoServerWriteTest {
    @Test
    fun `prefs save merges under companion_ruby without overwriting existing keys`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("echotalk_companion_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString(RubySpec.PREFS_KEY, """{"unrelated_key":"keep_me","aiden_note":"intact"}""").commit()

        val state = RubyState(
            points = 42,
            settings = RubySettings(rubyVisitsChats = true, dailyHelloNotification = false)
        )
        RubyPrefsStore.saveToPrefs(prefs, state)

        val raw = prefs.getString(RubySpec.PREFS_KEY, null)
        val obj = JSONObject(requireNotNull(raw))
        assertEquals("keep_me", obj.getString("unrelated_key"))
        assertEquals("intact", obj.getString("aiden_note"))
        assertEquals(42, obj.getInt("points"))

        val reloaded = RubyPrefsStore.load(context)
        assertEquals(42, reloaded.points)
        assertTrue(reloaded.settings.rubyVisitsChats)
        assertFalse(reloaded.settings.dailyHelloNotification)
    }

    @Test
    fun `reset ruby clears only ruby fields and preserves unrelated keys`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("echotalk_companion_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString(RubySpec.PREFS_KEY, """{"unrelated_key":"keep_me","points":75}""").commit()

        val reset = RubyPrefsStore.resetRubyOnly(context)
        assertEquals(0, reset.points)
        val obj = JSONObject(requireNotNull(prefs.getString(RubySpec.PREFS_KEY, null)))
        assertEquals("keep_me", obj.getString("unrelated_key"))
        assertEquals(0, obj.getInt("points"))
    }
}
