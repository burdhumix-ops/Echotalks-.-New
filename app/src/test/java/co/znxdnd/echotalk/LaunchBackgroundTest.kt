package co.znxdnd.echotalk

import android.content.Context
import android.content.res.Configuration
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LaunchBackgroundTest {

    @Test
    fun launchBackgroundColorsAreConfiguredForLightAndDarkModes() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val lightConfig = Configuration(baseContext.resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_NO
        }
        val darkConfig = Configuration(baseContext.resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_YES
        }

        val lightColor = ContextCompat.getColor(
            baseContext.createConfigurationContext(lightConfig),
            R.color.echo_launch_background
        )
        val darkColor = ContextCompat.getColor(
            baseContext.createConfigurationContext(darkConfig),
            R.color.echo_launch_background
        )

        assertEquals(0xFFF8F9FA.toInt(), lightColor)
        assertEquals(0xFF101218.toInt(), darkColor)
        assertNotEquals(lightColor, darkColor)
    }
}
