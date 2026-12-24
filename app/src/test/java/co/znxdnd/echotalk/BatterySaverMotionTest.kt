package co.znxdnd.echotalk

import android.content.Context
import android.os.PowerManager
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.ui.motion.isBatterySaverOn
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BatterySaverMotionTest {

    @Test
    fun isBatterySaverOnReflectsSystemPowerManagerState() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.getSystemService(PowerManager::class.java)
        val shadow = shadowOf(pm)

        shadow.setIsPowerSaveMode(false)
        assertFalse(isBatterySaverOn(context))

        shadow.setIsPowerSaveMode(true)
        assertTrue(isBatterySaverOn(context))
    }
}
