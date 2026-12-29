package co.znxdnd.echotalk.ui.screens.profile

import android.content.Context
import android.media.AudioManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.media.MusicPlaybackManager
import co.znxdnd.echotalk.translation.OfflineTranslationManager
import kotlinx.coroutines.CancellationException
import java.util.Locale

/** Pure helpers for Profile V2 runtime actions: contact card formatting and bio translation fallback. */
object ProfileContactCardHelper {
    fun buildContactCardText(displayName: String, handle: String, bio: String): String {
        val cleanHandle = handle.trim().let { if (it.startsWith("@") || it.isBlank()) it else "@$it" }
        val link = if (cleanHandle.isNotBlank()) ProfileLinkHelper.buildProfileLink(cleanHandle) else ""
        return buildString {
            append(displayName.ifBlank { "EchoTalk Member" })
            if (cleanHandle.isNotBlank()) append("\n$cleanHandle")
            if (bio.isNotBlank()) append("\n${bio.trim().take(160)}")
            if (link.isNotBlank()) append("\n$link")
        }
    }
}

data class BioTranslationOutcome(
    val translatedText: String? = null,
    val statusMessage: String? = null
)

object ProfileBioTranslationHelper {
    suspend fun translateBio(
        context: Context,
        bio: String,
        targetLanguageCode: String = Locale.getDefault().language.ifBlank { "en" }
    ): BioTranslationOutcome {
        val trimmed = bio.trim()
        if (trimmed.isEmpty()) return BioTranslationOutcome(statusMessage = "No bio to translate.")
        return OfflineTranslationManager.getInstance(context)
            .translate(text = trimmed, targetLanguageCode = targetLanguageCode)
            .fold(
                onSuccess = { res ->
                    BioTranslationOutcome(
                        translatedText = res.translatedText,
                        statusMessage = if (res.usedOfflineEngine) "Translated offline" else "Translated"
                    )
                },
                onFailure = { err ->
                    if (err is CancellationException) throw err
                    BioTranslationOutcome(
                        statusMessage = err.message?.takeIf { it.isNotBlank() }
                            ?: "Translation unavailable right now."
                    )
                }
            )
    }

    /** Formats a calm fallback hint if the device lacks audio focus for autoplay. */
    fun hasActiveAudioFocus(context: Context): Boolean {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return true
        return !am.isMusicActive
    }
}

/**
 * Section 21 runtime hook: strictly OFF by default. Fires [onGlance] at most once
 * when a friend opens another user's profile with the opt-in setting enabled.
 */
@Composable
fun AidenVisitorGlanceEffect(
    isFriend: Boolean,
    isOwnProfile: Boolean,
    onGlance: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var didGlance by remember(isFriend, isOwnProfile) { mutableStateOf(false) }

    LaunchedEffect(isFriend, isOwnProfile) {
        if (didGlance) return@LaunchedEffect
        val enabled = ProfileOptionalPreferences.isAidenNoticesVisitorsEnabled(context)
        if (AidenVisitorPolicy.shouldGlance(enabled, isFriend, isOwnProfile)) {
            didGlance = true
            onGlance()
        }
    }
}

/**
 * Section 22 runtime hook: strictly OFF by default. When enabled, plays the first
 * playable profile track at low volume for 20 s, then fades out smoothly over 2 s,
 * stopping immediately if the user leaves the profile.
 */
@Composable
fun ProfileAutoplayEffect(
    profileUserId: String,
    tracks: List<ProfileTrack>,
    isOwnProfile: Boolean,
    onAutoplayVolume: ((Float) -> Unit)? = null
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val playbackManager = remember { MusicPlaybackManager.getInstance() }
    var startedTrackId by remember(profileUserId) { mutableStateOf<String?>(null) }

    LaunchedEffect(profileUserId, tracks.size, isOwnProfile) {
        if (isOwnProfile || startedTrackId != null) return@LaunchedEffect
        val enabled = ProfileOptionalPreferences.isProfileSongAutoplayEnabled(context)
        val firstTrack = tracks.firstOrNull { it.source.equals("licensed", true) || it.source.equals("upload", true) }
        val hasFocus = ProfileBioTranslationHelper.hasActiveAudioFocus(context)
        if (!ProfileAutoplayPolicy.shouldAutoplay(enabled, firstTrack != null, hasFocus) || firstTrack == null) {
            return@LaunchedEffect
        }
        startedTrackId = firstTrack.id
        val platform = if (firstTrack.source.equals("upload", ignoreCase = true)) "Uploaded" else "Licensed"
        val playable = MusicTrack(
            videoId = firstTrack.trackRef.ifBlank { firstTrack.id },
            title = firstTrack.title,
            artist = firstTrack.artist,
            thumbnailUrl = firstTrack.artwork,
            durationSeconds = (firstTrack.durationMs / 1000L).toInt().coerceAtLeast(1),
            previewAudioUrl = firstTrack.trackRef.takeIf { it.startsWith("https://") },
            sourcePlatform = platform
        )
        playbackManager.toggleTrackPlayback(
            track = playable,
            messageId = firstTrack.id,
            conversationId = null,
            isPreviewMode = true
        )
        ProfileAutoplayPolicy.runAutoplayFade(
            onVolumeChanged = { vol -> onAutoplayVolume?.invoke(vol) },
            onStop = {
                if (startedTrackId == firstTrack.id) {
                    playbackManager.pause()
                }
            }
        )
    }

    DisposableEffect(profileUserId) {
        onDispose {
            val activeId = startedTrackId
            if (activeId != null && playbackManager.playbackState.value.activeMessageId == activeId) {
                playbackManager.pause()
            }
        }
    }
}
