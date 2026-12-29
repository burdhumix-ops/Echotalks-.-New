package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.ui.screens.profile.ProfileOptionalPreferences
import co.znxdnd.echotalk.ui.screens.profile.SharedMediaToolRules
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GridDensityTest {
    @Test
    fun densityCyclesThroughTwoThreeFourAndBackToTwo() {
        assertEquals(3, SharedMediaToolRules.nextDensity(2))
        assertEquals(4, SharedMediaToolRules.nextDensity(3))
        assertEquals(2, SharedMediaToolRules.nextDensity(4))
        assertEquals(2, SharedMediaToolRules.nextDensity(99))
    }

    @Test
    fun preferencePersistsAndClampsToTwoThroughFour() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(3, ProfileOptionalPreferences.getGridDensity(context))
        ProfileOptionalPreferences.setGridDensity(context, 4)
        assertEquals(4, ProfileOptionalPreferences.getGridDensity(context))
        ProfileOptionalPreferences.setGridDensity(context, 1)
        assertEquals(2, ProfileOptionalPreferences.getGridDensity(context))
        ProfileOptionalPreferences.setGridDensity(context, 10)
        assertEquals(4, ProfileOptionalPreferences.getGridDensity(context))
    }
}
