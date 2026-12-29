package co.znxdnd.echotalk.ui.screens.profile

import android.content.Context
import kotlinx.coroutines.delay

/**
 * Optional Profile V2 preferences — strictly OFF by default (Sections 21 & 22).
 * - "Aiden notices visitors" (Section 21.1)
 * - "Play my profile song when someone opens my profile" (Section 22.1)
 */
object ProfileOptionalPreferences {
    private const val PREFS_NAME = "profile_optional_prefs"
    private const val KEY_AIDEN_NOTICES_VISITORS = "aiden_notices_visitors"
    private const val KEY_AUTOPLAY_PROFILE_SONG = "autoplay_profile_song"
    private const val KEY_GRID_DENSITY = "shared_media_grid_density"
    private const val KEY_CHECKLIST_DISMISSED = "completion_checklist_dismissed"
    private const val KEY_BIO_SUGGESTION_DISMISSED = "completion_bio_suggestion_dismissed"
    private const val KEY_PREFERRED_SOUND_NAME = "profile_chat_sound_name"

    const val AUTOPLAY_DURATION_MS: Long = 20_000L
    const val AUTOPLAY_FADE_OUT_MS: Long = 2_000L
    const val AUTOPLAY_TARGET_VOLUME: Float = 0.22f

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isAidenNoticesVisitorsEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AIDEN_NOTICES_VISITORS, false)

    fun setAidenNoticesVisitorsEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AIDEN_NOTICES_VISITORS, enabled).apply()
    }

    fun isProfileSongAutoplayEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTOPLAY_PROFILE_SONG, false)

    fun setProfileSongAutoplayEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTOPLAY_PROFILE_SONG, enabled).apply()
    }

    fun getGridDensity(context: Context): Int =
        prefs(context).getInt(KEY_GRID_DENSITY, 3).coerceIn(2, 4)

    fun setGridDensity(context: Context, columns: Int) {
        prefs(context).edit().putInt(KEY_GRID_DENSITY, columns.coerceIn(2, 4)).apply()
    }

    fun isChecklistDismissed(context: Context): Boolean =
        prefs(context).getBoolean(KEY_CHECKLIST_DISMISSED, false)

    fun setChecklistDismissed(context: Context, dismissed: Boolean) {
        prefs(context).edit().putBoolean(KEY_CHECKLIST_DISMISSED, dismissed).apply()
    }

    fun isBioSuggestionDismissed(context: Context): Boolean =
        prefs(context).getBoolean(KEY_BIO_SUGGESTION_DISMISSED, false)

    fun setBioSuggestionDismissed(context: Context, dismissed: Boolean) {
        prefs(context).edit().putBoolean(KEY_BIO_SUGGESTION_DISMISSED, dismissed).apply()
    }

    fun getChatSoundName(context: Context): String =
        prefs(context).getString(KEY_PREFERRED_SOUND_NAME, "Default") ?: "Default"

    fun setChatSoundName(context: Context, name: String) {
        prefs(context).edit().putString(KEY_PREFERRED_SOUND_NAME, name).apply()
    }
}

/** Pure rules for Section 21: Aiden single calm glance when a friend visits. */
object AidenVisitorPolicy {
    fun shouldGlance(settingEnabled: Boolean, isFriend: Boolean, isOwnProfile: Boolean): Boolean =
        settingEnabled && isFriend && !isOwnProfile
}

/** Pure rules + fade runner for Section 22: 20 s low-volume autoplay + 2 s linear fade-out. */
object ProfileAutoplayPolicy {
    fun shouldAutoplay(
        settingEnabled: Boolean,
        hasTracks: Boolean,
        hasAudioFocus: Boolean
    ): Boolean = settingEnabled && hasTracks && hasAudioFocus

    fun fadeOutVolume(stepIndex: Int, totalSteps: Int, startVolume: Float = ProfileOptionalPreferences.AUTOPLAY_TARGET_VOLUME): Float {
        if (totalSteps <= 0) return 0f
        val progress = (stepIndex.toFloat() / totalSteps.toFloat()).coerceIn(0f, 1f)
        return startVolume * (1f - progress)
    }

    suspend fun runAutoplayFade(
        holdMs: Long = ProfileOptionalPreferences.AUTOPLAY_DURATION_MS,
        fadeMs: Long = ProfileOptionalPreferences.AUTOPLAY_FADE_OUT_MS,
        fadeSteps: Int = 10,
        onVolumeChanged: (Float) -> Unit,
        onStop: () -> Unit
    ) {
        onVolumeChanged(ProfileOptionalPreferences.AUTOPLAY_TARGET_VOLUME)
        delay(holdMs)
        val stepDelay = (fadeMs / fadeSteps.coerceAtLeast(1)).coerceAtLeast(1L)
        for (i in 1..fadeSteps) {
            onVolumeChanged(fadeOutVolume(i, fadeSteps))
            delay(stepDelay)
        }
        onStop()
    }
}
