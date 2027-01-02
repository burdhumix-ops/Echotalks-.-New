package co.znxdnd.echotalk.ui.screens.profile

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.companion.interaction.AnchorRole
import co.znxdnd.echotalk.companion.interaction.InteractionAnchor
import co.znxdnd.echotalk.companion.interaction.InteractiveResponseType
import co.znxdnd.echotalk.companion.interaction.registerInteractiveElement
import co.znxdnd.echotalk.companion.physics.SurfaceMaterial
import co.znxdnd.echotalk.companion.physics.SurfaceShape
import co.znxdnd.echotalk.companion.physics.registerPhysicsSurface
import co.znxdnd.echotalk.data.experience.SavedMoment
import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.data.repository.isVisibleInPicker
import co.znxdnd.echotalk.media.MusicPlaybackManager
import co.znxdnd.echotalk.ui.components.BlueTickBadge
import co.znxdnd.echotalk.ui.components.viewportFadeIn
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseCyan
import co.znxdnd.echotalk.ui.theme.AuroraPulseElectricBlue
import co.znxdnd.echotalk.ui.theme.AuroraPulseMagenta
import co.znxdnd.echotalk.ui.theme.AuroraPulseRoyalBlue
import co.znxdnd.echotalk.ui.theme.AuroraPulseTurquoise
import co.znxdnd.echotalk.ui.theme.AuroraPulseViolet
import co.znxdnd.echotalk.ui.theme.LiveThemePalettes
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.echoAdaptiveGlassBorder
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor

@Composable
fun OwnProfilePlaylistBlock(
    profileTracks: List<ProfileTrack>,
    musicVisibility: String,
    previewAsOthers: Boolean,
    isEditingPlaylist: Boolean,
    onToggleEditPlaylist: () -> Unit,
    playingTrackId: String?,
    backgroundPlaybackEnabled: Boolean,
    onRemoveTrack: (ProfileTrack) -> Unit,
    onMoveTrack: (Int, Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!previewAsOthers) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Profile music (${profileTracks.size}/20)",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = onToggleEditPlaylist,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("profile_playlist_edit_toggle")
                ) {
                    Text(if (isEditingPlaylist) "Done" else "Reorder / remove")
                }
            }
        }
        ProfilePlaylistBar(
            tracks = profileTracks,
            visibility = musicVisibility,
            isOwner = true,
            isFriend = false,
            isEditMode = isEditingPlaylist && !previewAsOthers,
            playingTrackId = playingTrackId,
            backgroundPlaybackEnabled = backgroundPlaybackEnabled,
            onPlayTrack = { track ->
                val platform = if (track.source.equals("upload", ignoreCase = true)) "Uploaded" else "Licensed"
                val playable = MusicTrack(
                    videoId = track.trackRef.ifBlank { track.id },
                    title = track.title,
                    artist = track.artist,
                    thumbnailUrl = track.artwork,
                    durationSeconds = (track.durationMs / 1000L).toInt().coerceAtLeast(1),
                    previewAudioUrl = track.trackRef.takeIf { it.startsWith("https://") },
                    sourcePlatform = platform
                )
                MusicPlaybackManager.getInstance().toggleTrackPlayback(
                    track = playable,
                    messageId = track.id,
                    conversationId = null,
                    isPreviewMode = false
                )
            },
            onPausePlayback = { MusicPlaybackManager.getInstance().pause() },
            onRemoveTrack = onRemoveTrack,
            onMoveTrack = onMoveTrack
        )
    }
}

@Composable
fun OwnProfileVerificationCard(
    currentUser: User,
    onOpenVerification: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .viewportFadeIn(staggerIndex = 1, key = "profile_verification_card")
            .registerPhysicsSurface(
                surfaceId = "profile_verification_card_surface",
                material = SurfaceMaterial.INTERACTIVE_CARD,
                shape = SurfaceShape.RECTANGLE
            )
            .registerInteractiveElement(
                elementId = "profile_verification_card_surface",
                isInteractive = true,
                isGrabbable = true,
                isSittable = true,
                anchors = listOf(
                    InteractionAnchor("verify_card_sit", AnchorRole.SIT_SPOT, 0.5f, 0f),
                    InteractionAnchor("verify_card_hang", AnchorRole.HANG_EDGE, 0.12f, 0f),
                    InteractionAnchor("verify_card_peek", AnchorRole.PEEK_CORNER, 0.9f, 0f)
                ),
                responseType = InteractiveResponseType.PEEK_EDGE,
                isSafeForAutonomousPlay = true
            )
            .clip(RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        color = echoAdaptiveSurfaceColor(AuroraGlassTint.BLUE, MaterialTheme.colorScheme.surfaceContainerHigh),
        border = echoAdaptiveGlassBorder(AuroraGlassTint.BLUE),
        tonalElevation = if (ThemeManager.colors.isGlassyAtmospheric) 0.dp else 2.dp
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (currentUser.isVerified) {
                        BlueTickBadge(size = 20.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = "Verification",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = "Blue Tick Verification",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = when {
                        currentUser.isVerified -> Color(0x330095F6)
                        currentUser.verificationStatus == "pending" -> Color(0x33F59E0B)
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Text(
                        text = when {
                            currentUser.isVerified -> "Verified"
                            currentUser.verificationStatus == "pending" -> "In Review"
                            else -> "Not verified yet"
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            currentUser.isVerified -> Color(0xFF0095F6)
                            currentUser.verificationStatus == "pending" -> Color(0xFFF59E0B)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = if (currentUser.isVerified) {
                    "Your account has the blue tick badge."
                } else {
                    "Take a quick camera picture to request the blue tick badge. Your picture is deleted after review."
                },
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 16.sp
            )

            if (!currentUser.isVerified) {
                Button(
                    onClick = onOpenVerification,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("profile_get_blue_tick_button")
                ) {
                    Icon(Icons.Default.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Get the blue tick",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

@Composable
fun OwnProfileSavedMomentsCard(
    savedMoments: List<SavedMoment>,
    onAddNoteClick: () -> Unit,
    onRemoveMoment: (SavedMoment) -> Unit,
    onOpenMoment: (String?) -> Unit = {},
    onOpenMomentsFeed: () -> Unit = {}
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("profile_saved_moments_card")
            .viewportFadeIn(staggerIndex = 2, key = "profile_saved_moments_card")
            .clip(RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        color = echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surfaceContainerHigh),
        border = echoAdaptiveGlassBorder(AuroraGlassTint.CYAN),
        tonalElevation = if (ThemeManager.colors.isGlassyAtmospheric) 0.dp else 2.dp
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = "Saved Moments",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Saved Moments (${savedMoments.size})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = onOpenMomentsFeed,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("profile_open_moments_feed_btn")
                    ) {
                        Text("Feed", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(
                        onClick = onAddNoteClick,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("profile_add_moment_note_button")
                    ) {
                        Text("+ Add Note", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (savedMoments.isEmpty()) {
                Text(
                    text = "Long-press any message in a chat or room and tap Save Moment, or add a personal note here.",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 16.sp
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    savedMoments.take(5).forEach { moment ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenMoment(moment.id) }
                                .testTag("saved_moment_row_${moment.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${moment.title} • ${moment.sourceLabel}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = moment.snippet,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveMoment(moment) },
                                    modifier = Modifier.testTag("remove_saved_moment_${moment.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove saved moment",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OwnProfileThemesCard(
    activeTheme: AppTheme,
    onSelectTheme: (AppTheme) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .viewportFadeIn(staggerIndex = 3, key = "profile_theme_card")
            .registerPhysicsSurface(
                surfaceId = "profile_theme_card_surface",
                material = SurfaceMaterial.INTERACTIVE_CARD,
                shape = SurfaceShape.RECTANGLE
            )
            .registerInteractiveElement(
                elementId = "profile_theme_card_surface",
                isInteractive = true,
                isGrabbable = true,
                isSittable = true,
                anchors = listOf(
                    InteractionAnchor("theme_card_sit", AnchorRole.SIT_SPOT, 0.5f, 0f),
                    InteractionAnchor("theme_card_hang", AnchorRole.HANG_EDGE, 0.12f, 0f),
                    InteractionAnchor("theme_card_peek", AnchorRole.PEEK_CORNER, 0.9f, 0f)
                ),
                responseType = InteractiveResponseType.ELASTIC_NUDGE,
                isSafeForAutonomousPlay = true
            )
            .clip(RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        color = echoAdaptiveSurfaceColor(AuroraGlassTint.VIOLET, MaterialTheme.colorScheme.surfaceContainerHigh),
        tonalElevation = if (ThemeManager.colors.isAuroraPulse) 0.dp else 2.dp
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Color Themes (${AppTheme.entries.count { it.isVisibleInPicker() }} Styles)",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(text = "Instant UI Switch", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            val semanticColors = ThemeManager.semanticColors
            val isAuroraPulse = ThemeManager.colors.isAuroraPulse
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTheme.entries.filter { it.isVisibleInPicker() }.forEach { t ->
                    val isSelected = activeTheme == t
                    val rowHighlight = when (t) {
                        AppTheme.AURORA_PULSE -> AuroraPulseCyan.copy(alpha = 0.24f)
                        else -> semanticColors.pinkHighlight.copy(alpha = 0.22f)
                    }
                    val animatedBg by animateColorAsState(
                        targetValue = if (isSelected) rowHighlight else echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surfaceVariant),
                        label = "ThemeSelectionBg"
                    )
                    val swatchColors = themeSwatchColors(t)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectTheme(t) },
                        shape = RoundedCornerShape(14.dp),
                        color = animatedBg
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(swatchColors))
                                        .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                                )
                                Column {
                                    Text(
                                        text = t.displayName,
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (isSelected) {
                                            if (isAuroraPulse) AuroraPulseRoyalBlue else semanticColors.selectedBorder
                                        } else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(text = t.description, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (isSelected) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = "Active",
                                    tint = if (isAuroraPulse) AuroraPulseRoyalBlue else semanticColors.selectedBorder
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun themeSwatchColors(t: AppTheme): List<Color> = when (t) {
    AppTheme.BLACK -> listOf(Color(0xFF000000), Color(0xFF141418), Color(0xFFFFFFFF))
    AppTheme.EMBER_SMOKE -> listOf(LiveThemePalettes.EmberSmoke.base, LiveThemePalettes.EmberSmoke.smoke2, LiveThemePalettes.EmberSmoke.smoke3)
    AppTheme.OCEAN_HAZE -> listOf(LiveThemePalettes.OceanHaze.base, LiveThemePalettes.OceanHaze.smoke2, LiveThemePalettes.OceanHaze.smoke3)
    AppTheme.VIOLET_DUSK -> listOf(LiveThemePalettes.VioletDusk.base, LiveThemePalettes.VioletDusk.smoke2, LiveThemePalettes.VioletDusk.smoke3)
    AppTheme.FOREST_MIST -> listOf(LiveThemePalettes.ForestMist.base, LiveThemePalettes.ForestMist.smoke2, LiveThemePalettes.ForestMist.smoke3)
    AppTheme.ROSE_CLOUD -> listOf(LiveThemePalettes.RoseCloud.base, LiveThemePalettes.RoseCloud.smoke2, LiveThemePalettes.RoseCloud.smoke3)
    AppTheme.AURORA_PULSE -> listOf(AuroraPulseTurquoise, AuroraPulseCyan, AuroraPulseElectricBlue, AuroraPulseViolet, AuroraPulseMagenta)
    AppTheme.AURORA_BLOOM -> listOf(Color(0xFF7BE4D5), Color(0xFF7FA3FF), Color(0xFFF39CC3))
    AppTheme.MINT_GLOW -> listOf(co.znxdnd.echotalk.ui.theme.MintGlowPrimary, co.znxdnd.echotalk.ui.theme.MintGlowBg, co.znxdnd.echotalk.ui.theme.MintGlowCard)
    AppTheme.MINT_GLOW_LIVE -> listOf(co.znxdnd.echotalk.ui.theme.MintGlowSmokeBright, co.znxdnd.echotalk.ui.theme.MintGlowSmokeMist, co.znxdnd.echotalk.ui.theme.MintGlowBg)
    AppTheme.PINK_BLUSH -> listOf(co.znxdnd.echotalk.ui.theme.PinkBlushPrimary, co.znxdnd.echotalk.ui.theme.PinkBlushSoftRose, co.znxdnd.echotalk.ui.theme.PinkBlushBg)
    AppTheme.CLASSIC -> listOf(Color(0xFF2563EB), Color(0xFF60A5FA), Color(0xFFF1F5F9))
    AppTheme.IOS_GLASS -> listOf(co.znxdnd.echotalk.ui.theme.IosGlassAccent, co.znxdnd.echotalk.ui.theme.IosGlassBg, co.znxdnd.echotalk.ui.theme.IosGlassSurface)
    AppTheme.WARM_SAND -> listOf(co.znxdnd.echotalk.ui.theme.WarmSandAccent, co.znxdnd.echotalk.ui.theme.WarmSandBg, co.znxdnd.echotalk.ui.theme.WarmSandSurface)
    AppTheme.MIDNIGHT_EMERALD -> listOf(co.znxdnd.echotalk.ui.theme.EmeraldAccent, co.znxdnd.echotalk.ui.theme.EmeraldBg, co.znxdnd.echotalk.ui.theme.EmeraldCard)
    AppTheme.OBSIDIAN -> listOf(co.znxdnd.echotalk.ui.theme.ObsidianAccent, co.znxdnd.echotalk.ui.theme.ObsidianBg, co.znxdnd.echotalk.ui.theme.ObsidianCard)
    AppTheme.VELVET_ROSE_GOLD -> listOf(co.znxdnd.echotalk.ui.theme.VelvetRoseGoldPrimary, co.znxdnd.echotalk.ui.theme.VelvetMidnightSlateBg, co.znxdnd.echotalk.ui.theme.VelvetGoldAccent)
    AppTheme.MIDNIGHT_SLATE -> listOf(Color(0xFF38BDF8), Color(0xFF0F172A), Color(0xFF818CF8))
    AppTheme.SPECIAL_AIKO -> listOf(Color(0xFFD9607F), Color(0xFFF4A7BC), Color(0xFF8E8CC9))
    AppTheme.SPECIAL_WEB -> listOf(Color(0xFFC9A7EB), Color(0xFF0E0814), Color(0xFFE88AC0))
}

@Composable
fun OwnProfilePersonaSwitcherCard(
    users: List<User>,
    currentUserId: String,
    onSelectUser: (User) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .viewportFadeIn(staggerIndex = 4, key = "profile_persona_card")
            .registerPhysicsSurface(
                surfaceId = "profile_persona_card_surface",
                material = SurfaceMaterial.INTERACTIVE_CARD,
                shape = SurfaceShape.RECTANGLE
            )
            .registerInteractiveElement(
                elementId = "profile_persona_card_surface",
                isInteractive = true,
                isGrabbable = true,
                isSittable = true,
                anchors = listOf(
                    InteractionAnchor("persona_card_sit", AnchorRole.SIT_SPOT, 0.5f, 0f),
                    InteractionAnchor("persona_card_hang", AnchorRole.HANG_EDGE, 0.14f, 0f),
                    InteractionAnchor("persona_card_peek", AnchorRole.PEEK_CORNER, 0.9f, 0f)
                ),
                responseType = InteractiveResponseType.PEEK_EDGE,
                isSafeForAutonomousPlay = true
            )
            .clip(RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        color = echoAdaptiveSurfaceColor(AuroraGlassTint.PINK, MaterialTheme.colorScheme.surfaceContainerHigh),
        border = echoAdaptiveGlassBorder(AuroraGlassTint.PINK),
        tonalElevation = if (ThemeManager.colors.isGlassyAtmospheric) 0.dp else 2.dp
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Switch Active Persona / Viewpoint",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Preview the app from another crew member's perspective:",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                users.take(4).forEach { u ->
                    val isMe = u.id == currentUserId
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectUser(u) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isMe) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(text = u.name.take(1), fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            Text(text = u.name.split(" ")[0], fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OwnProfileTimeCapsulesCard(
    onOpenTimeCapsules: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = echoAdaptiveSurfaceColor(AuroraGlassTint.VIOLET, MaterialTheme.colorScheme.surfaceContainerLow),
        border = echoAdaptiveGlassBorder(AuroraGlassTint.VIOLET),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenTimeCapsules)
            .testTag("profile_time_capsules_button")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Time capsules",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Letters that open on a day you choose",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "Open",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
