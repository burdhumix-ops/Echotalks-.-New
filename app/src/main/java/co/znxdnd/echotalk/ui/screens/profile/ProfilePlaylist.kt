package co.znxdnd.echotalk.ui.screens.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import coil.compose.AsyncImage
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Matches verified `profile_tracks` table schema. */
@Serializable
data class ProfileTrack(
    val id: String = "",
    @SerialName("user_id") val userId: String = "",
    val title: String = "",
    val artist: String = "",
    val artwork: String = "",
    val source: String = "licensed",
    @SerialName("track_ref") val trackRef: String = "",
    @SerialName("duration_ms") val durationMs: Long = 0L,
    val position: Int = 0,
    @SerialName("created_at") val createdAt: String? = null
)

object ProfilePlaylistRules {
    const val MAX_TRACKS = 20
    const val DUPLICATE_MESSAGE = "Already on your profile"
    const val FULL_MESSAGE = "Your profile can hold up to 20 songs."
    private val ALLOWED_SOURCES = setOf("licensed", "upload")

    fun isAllowedSource(source: String): Boolean =
        source.trim().lowercase() in ALLOWED_SOURCES

    fun validateAddition(existing: List<ProfileTrack>, candidate: ProfileTrack): String? = when {
        !isAllowedSource(candidate.source) -> "Only licensed or uploaded tracks can be added to a profile."
        existing.any { it.trackRef.isNotBlank() && it.trackRef == candidate.trackRef } -> DUPLICATE_MESSAGE
        existing.size >= MAX_TRACKS -> FULL_MESSAGE
        else -> null
    }

    fun canViewPlaylist(visibility: String, isOwner: Boolean, isFriend: Boolean): Boolean = when (visibility.lowercase()) {
        "everyone" -> true
        "friends" -> isOwner || isFriend
        "only_me" -> isOwner
        else -> isOwner
    }

    fun reorder(tracks: List<ProfileTrack>, fromIndex: Int, toIndex: Int): List<ProfileTrack> {
        if (fromIndex !in tracks.indices || toIndex !in tracks.indices || fromIndex == toIndex) return tracks
        val mutable = tracks.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        return mutable.mapIndexed { idx, track -> track.copy(position = idx) }
    }

    fun shouldStopPlaybackOnLeave(startedOnProfile: Boolean, backgroundPlaybackEnabled: Boolean): Boolean =
        startedOnProfile && !backgroundPlaybackEnabled
}

/** Loads up to 20 profile tracks ordered by `position`. Never logs track references. */
suspend fun fetchProfileTracks(userId: String): Result<List<ProfileTrack>> = runCatching {
    if (userId.isBlank()) return@runCatching emptyList()
    val client = SupabaseClientProvider.getClientOrNull()
        ?: error("Unable to load profile music while offline.")
    client.postgrest["profile_tracks"].select {
        filter { eq("user_id", userId) }
        order("position", Order.ASCENDING)
        limit(ProfilePlaylistRules.MAX_TRACKS.toLong())
    }.decodeList<ProfileTrack>()
}

/** Inserts a licensed or uploaded track into `profile_tracks`, enforcing duplicate and 20-song limits. */
suspend fun addTrackToProfile(
    userId: String,
    existing: List<ProfileTrack>,
    candidate: ProfileTrack
): Result<ProfileTrack> = runCatching {
    val rejection = ProfilePlaylistRules.validateAddition(existing, candidate)
    if (rejection != null) error(rejection)
    val client = SupabaseClientProvider.getClientOrNull()
        ?: error("Unable to save track while offline.")
    val nextPos = existing.size
    val payload = buildJsonObject {
        put("user_id", userId)
        put("title", candidate.title)
        put("artist", candidate.artist)
        put("artwork", candidate.artwork)
        put("source", candidate.source.lowercase())
        put("track_ref", candidate.trackRef)
        put("duration_ms", candidate.durationMs)
        put("position", nextPos)
    }
    client.postgrest["profile_tracks"].insert(payload) { select() }.decodeSingle<ProfileTrack>()
}

suspend fun removeProfileTrack(trackId: String): Result<Unit> = runCatching {
    val client = SupabaseClientProvider.getClientOrNull()
        ?: error("Unable to remove track while offline.")
    client.postgrest["profile_tracks"].delete {
        filter { eq("id", trackId) }
    }
}

suspend fun saveProfileTrackOrder(ordered: List<ProfileTrack>): Result<Unit> = runCatching {
    val client = SupabaseClientProvider.getClientOrNull()
        ?: error("Unable to reorder tracks while offline.")
    ordered.forEachIndexed { index, track ->
        if (track.id.isNotBlank()) {
            client.postgrest["profile_tracks"].update(
                buildJsonObject { put("position", index) }
            ) {
                filter { eq("id", track.id) }
            }
        }
    }
}

/**
 * Swipeable playlist bar under the avatar showing up to 20 tracks.
 * Hidden automatically when empty or disallowed by `music` visibility.
 * Stops playback started here when leaving unless background playback is enabled.
 */
@Composable
fun ProfilePlaylistBar(
    tracks: List<ProfileTrack>,
    visibility: String,
    isOwner: Boolean,
    isFriend: Boolean,
    isEditMode: Boolean = false,
    playingTrackId: String? = null,
    backgroundPlaybackEnabled: Boolean = false,
    onPlayTrack: (ProfileTrack) -> Unit,
    onPausePlayback: () -> Unit,
    onRemoveTrack: (ProfileTrack) -> Unit = {},
    onMoveTrack: (fromIndex: Int, toIndex: Int) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val allowed = ProfilePlaylistRules.canViewPlaylist(visibility, isOwner, isFriend)
    val visibleTracks = remember(tracks) { tracks.filter { ProfilePlaylistRules.isAllowedSource(it.source) }.take(ProfilePlaylistRules.MAX_TRACKS) }
    var startedHere by remember { mutableStateOf(false) }

    DisposableEffect(backgroundPlaybackEnabled) {
        onDispose {
            if (ProfilePlaylistRules.shouldStopPlaybackOnLeave(startedHere, backgroundPlaybackEnabled)) {
                onPausePlayback()
            }
        }
    }

    if (!allowed || visibleTracks.isEmpty()) return

    val pagerState = rememberPagerState(pageCount = { visibleTracks.size })
    HorizontalPager(
        state = pagerState,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("profile_playlist_bar")
    ) { page ->
        val track = visibleTracks[page]
        val isPlaying = playingTrackId == track.id
        Surface(
            shape = ProfileUiTokens.CardShape,
            color = profileCardContainerColor(),
            modifier = Modifier.fillMaxWidth().padding(end = if (visibleTracks.size > 1) 6.dp else 0.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                if (track.artwork.isNotBlank()) {
                    AsyncImage(
                        model = track.artwork,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                            .profileLayerBlur(ProfileBlurSpecs.PLAYLIST_BACKDROP_BLUR)
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = ProfileBlurSpecs.PLAYLIST_OVERLAY_ALPHA))
                    )
                }
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(ProfileUiTokens.PlaylistArtworkSize).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            if (track.artwork.isNotBlank()) {
                                AsyncImage(
                                    model = track.artwork,
                                    contentDescription = track.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(Icons.Default.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = track.artist,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isOwner && isEditMode) {
                            IconButton(
                                onClick = { if (page > 0) onMoveTrack(page, page - 1) },
                                enabled = page > 0,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = "Move track earlier")
                            }
                            IconButton(
                                onClick = { if (page < visibleTracks.lastIndex) onMoveTrack(page, page + 1) },
                                enabled = page < visibleTracks.lastIndex,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = "Move track later")
                            }
                            IconButton(
                                onClick = { onRemoveTrack(track) },
                                modifier = Modifier.size(48.dp).testTag("profile_track_remove_${track.id}")
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Remove track")
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    if (isPlaying) {
                                        onPausePlayback()
                                    } else {
                                        startedHere = true
                                        onPlayTrack(track)
                                    }
                                },
                                modifier = Modifier.size(48.dp).testTag("profile_track_toggle_${track.id}")
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause track" else "Play track",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = if (isPlaying) 0.85f else 0.18f))
                            .padding(vertical = 1.dp)
                    )
                }
            }
        }
    }
}
