package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.ui.screens.profile.AidenVisitorPolicy
import co.znxdnd.echotalk.ui.screens.profile.ProfileOptionalPreferences
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AidenVisitorTest {
    @Test
    fun settingDefaultsToOffAndCanBeToggled() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertFalse(ProfileOptionalPreferences.isAidenNoticesVisitorsEnabled(context))
        ProfileOptionalPreferences.setAidenNoticesVisitorsEnabled(context, true)
        assertTrue(ProfileOptionalPreferences.isAidenNoticesVisitorsEnabled(context))
    }

    @Test
    fun glancePolicyRequiresEnabledFriendAndNotOwnProfile() {
        assertFalse(AidenVisitorPolicy.shouldGlance(settingEnabled = false, isFriend = true, isOwnProfile = false))
        assertFalse(AidenVisitorPolicy.shouldGlance(settingEnabled = true, isFriend = false, isOwnProfile = false))
        assertFalse(AidenVisitorPolicy.shouldGlance(settingEnabled = true, isFriend = true, isOwnProfile = true))
        assertTrue(AidenVisitorPolicy.shouldGlance(settingEnabled = true, isFriend = true, isOwnProfile = false))
    }
}
