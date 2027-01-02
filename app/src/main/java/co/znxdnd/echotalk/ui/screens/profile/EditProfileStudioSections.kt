package co.znxdnd.echotalk.ui.screens.profile

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.ui.components.AUDIO_PRESET_SNIPPETS
import co.znxdnd.echotalk.ui.components.IdentityFieldRow
import co.znxdnd.echotalk.ui.components.SUPPORT_EMAIL
import co.znxdnd.echotalk.ui.components.countryFlagForCode
import co.znxdnd.echotalk.ui.components.countryNameForCode
import co.znxdnd.echotalk.ui.components.design.ESectionHeader
import co.znxdnd.echotalk.ui.components.rememberBoundedImageRequest
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.EchoTypeScale
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.echoAdaptiveGlassBorder
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import kotlinx.coroutines.launch

enum class EditStudioTab(val title: String, val tag: String) {
    IDENTITY_BIO("Identity & Bio", "edit_studio_tab_identity"),
    PHOTOS_GRID("Photos & Grid", "edit_studio_tab_photos"),
    QUESTIONS("Questions", "edit_studio_tab_questions"),
    VIBE_PRIVACY("Sound & Privacy", "edit_studio_tab_vibe")
}

private val BIO_STARTER_VIBES = listOf(
    "Late-night lo-fi & deep talks",
    "Chasing sunsets, coffee & playlists",
    "Quiet thinker, curious storyteller",
    "Always down for chess or cozy rooms"
)

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun StudioIdentityAndBioSection(
    serverUser: User,
    name: String,
    onNameChange: (String) -> Unit,
    handle: String,
    onHandleChange: (String) -> Unit,
    bio: String,
    onBioChange: (String) -> Unit,
    gender: String,
    onGenderChange: (String) -> Unit,
    selectedAge: Int,
    ageChanged: Boolean,
    isAgeSetOnServer: Boolean,
    canEditAge: Boolean,
    ageHelperText: String,
    selectedCountryCode: String,
    countryChanged: Boolean,
    isCountrySetOnServer: Boolean,
    canEditCountry: Boolean,
    countryHelperText: String,
    isRefreshingServer: Boolean,
    onOpenAgeDialog: () -> Unit,
    onOpenCountryDialog: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surfaceContainerHigh),
        border = echoAdaptiveGlassBorder(AuroraGlassTint.CYAN),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ESectionHeader(title = "Identity & Story")

            val nameRequester = remember { BringIntoViewRequester() }
            val handleRequester = remember { BringIntoViewRequester() }
            val bioRequester = remember { BringIntoViewRequester() }

            OutlinedTextField(
                value = name,
                onValueChange = { onNameChange(it.take(ProfileFieldLimits.MAX_DISPLAY_NAME)) },
                label = { Text("Display Name") },
                supportingText = { Text("${name.length}/${ProfileFieldLimits.MAX_DISPLAY_NAME}") },
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(nameRequester)
                    .onFocusChanged { if (it.isFocused) scope.launch { nameRequester.bringIntoView() } }
                    .testTag("studio_display_name_input"),
                shape = RoundedCornerShape(14.dp),
                singleLine = true
            )

            UsernameEditField(
                currentUsername = serverUser.handle,
                value = handle,
                onValueChange = onHandleChange,
                usernameChangedAtIso = serverUser.usernameChangedAt,
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(handleRequester)
                    .onFocusChanged { if (it.isFocused) scope.launch { handleRequester.bringIntoView() } }
            )

            OutlinedTextField(
                value = bio,
                onValueChange = { onBioChange(it.take(ProfileFieldLimits.MAX_BIO)) },
                label = { Text("Bio & Vibe") },
                placeholder = { Text("Write what brings you to EchoTalks...") },
                supportingText = { Text("${bio.length}/${ProfileFieldLimits.MAX_BIO}") },
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(bioRequester)
                    .onFocusChanged { if (it.isFocused) scope.launch { bioRequester.bringIntoView() } }
                    .testTag("studio_bio_input"),
                shape = RoundedCornerShape(14.dp),
                minLines = 3,
                maxLines = 5
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Quick Bio Starters",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BIO_STARTER_VIBES.forEachIndexed { idx, starter ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = echoAdaptiveSurfaceColor(
                                AuroraGlassTint.BLUE,
                                MaterialTheme.colorScheme.surfaceVariant
                            ),
                            border = echoAdaptiveGlassBorder(AuroraGlassTint.BLUE, width = 0.7.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { onBioChange(starter.take(ProfileFieldLimits.MAX_BIO)) }
                                .testTag("studio_bio_starter_$idx")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = starter,
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Gender", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Male", "Female", "Non-Binary").forEach { g ->
                        FilterChip(
                            selected = gender.equals(g, ignoreCase = true),
                            onClick = { onGenderChange(g) },
                            label = { Text(g, fontSize = 11.5.sp) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = echoAdaptiveSurfaceColor(AuroraGlassTint.BLUE, MaterialTheme.colorScheme.surfaceContainerHigh),
        border = echoAdaptiveGlassBorder(AuroraGlassTint.BLUE),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ESectionHeader(title = "Verified Details")

            IdentityFieldRow(
                title = if (!isAgeSetOnServer && !ageChanged) "Age: Not set" else "Age: $selectedAge",
                subtitle = when {
                    isRefreshingServer -> "Syncing profile..."
                    !isAgeSetOnServer && ageChanged -> "Will be saved when you tap Save"
                    else -> ageHelperText
                },
                actionLabel = when {
                    isRefreshingServer -> null
                    !canEditAge -> null
                    !isAgeSetOnServer && !ageChanged -> "Set your age"
                    else -> "Change"
                },
                showSupportButton = !isRefreshingServer && !canEditAge && SUPPORT_EMAIL.isNotBlank(),
                onSupportClick = {
                    val mailIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$SUPPORT_EMAIL"))
                    runCatching { context.startActivity(mailIntent) }
                },
                onActionClick = onOpenAgeDialog,
                rowTag = "edit_profile_age_row",
                actionTag = "edit_profile_age_action"
            )

            val displayCountryFlag = countryFlagForCode(selectedCountryCode)
            val displayCountryName = countryNameForCode(selectedCountryCode)
            IdentityFieldRow(
                title = if (!isCountrySetOnServer && !countryChanged) {
                    "Country: Not set"
                } else if (displayCountryName != null) {
                    "Country: " + listOf(displayCountryFlag, displayCountryName)
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                } else {
                    "Country: Not set"
                },
                subtitle = when {
                    isRefreshingServer -> "Syncing profile..."
                    !isCountrySetOnServer && countryChanged -> "Will be saved when you tap Save"
                    else -> countryHelperText
                },
                actionLabel = when {
                    isRefreshingServer -> null
                    !canEditCountry -> null
                    !isCountrySetOnServer && !countryChanged -> "Set your country"
                    else -> "Change"
                },
                showSupportButton = !isRefreshingServer && !canEditCountry && SUPPORT_EMAIL.isNotBlank(),
                onSupportClick = {
                    val mailIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$SUPPORT_EMAIL"))
                    runCatching { context.startActivity(mailIntent) }
                },
                onActionClick = onOpenCountryDialog,
                rowTag = "edit_profile_country_row",
                actionTag = "edit_profile_country_action"
            )
        }
    }
}

@Composable
internal fun StudioPhotosAndGridSection(
    photos: List<String>,
    bannerUrl: String,
    isUploadingPhoto: Boolean,
    uploadProgressText: String?,
    onAddPhotosClick: () -> Unit,
    onAddBannerClick: () -> Unit,
    onClearBanner: () -> Unit,
    onEditPhotoAt: (Int) -> Unit,
    onMakePrimary: (Int) -> Unit,
    onMovePhoto: (Int, Int) -> Unit,
    onDeletePhoto: (Int) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surfaceContainerHigh),
        border = echoAdaptiveGlassBorder(AuroraGlassTint.CYAN),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    ESectionHeader(title = "Profile & Grid Pictures (${photos.size}/6)")
                    Text(
                        text = "Slot 1 is your main avatar. Tap a picture to edit, or reorder your grid.",
                        fontSize = EchoTypeScale.minFontSize,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (photos.size < 6) {
                    OutlinedButton(
                        onClick = onAddPhotosClick,
                        enabled = !isUploadingPhoto,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("studio_add_grid_photo_btn")
                    ) {
                        if (isUploadingPhoto) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(uploadProgressText ?: "Add Photo", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (photos.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = echoAdaptiveSurfaceColor(AuroraGlassTint.BLUE, MaterialTheme.colorScheme.surfaceVariant),
                    border = echoAdaptiveGlassBorder(AuroraGlassTint.BLUE),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(enabled = !isUploadingPhoto, onClick = onAddPhotosClick)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Default.AddPhotoAlternate,
                            contentDescription = "Add first profile photo",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Tap to upload your first profile picture", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                // 3-column grid rows (up to 6 photos) cleanly nested inside main scroll
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    photos.chunked(3).forEachIndexed { rowIdx, rowPhotos ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowPhotos.forEachIndexed { colIdx, photoUrl ->
                                val globalIdx = rowIdx * 3 + colIdx
                                GridPhotoManageTile(
                                    photoUrl = photoUrl,
                                    index = globalIdx,
                                    totalCount = photos.size,
                                    enabled = !isUploadingPhoto,
                                    onEdit = { onEditPhotoAt(globalIdx) },
                                    onMakePrimary = { onMakePrimary(globalIdx) },
                                    onMoveLeft = { if (globalIdx > 0) onMovePhoto(globalIdx, globalIdx - 1) },
                                    onMoveRight = { if (globalIdx < photos.lastIndex) onMovePhoto(globalIdx, globalIdx + 1) },
                                    onDelete = { onDeletePhoto(globalIdx) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(3 - rowPhotos.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }

    // Banner section
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = echoAdaptiveSurfaceColor(AuroraGlassTint.VIOLET, MaterialTheme.colorScheme.surfaceContainerHigh),
        border = echoAdaptiveGlassBorder(AuroraGlassTint.VIOLET),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    ESectionHeader(title = "Profile Banner Header")
                    Text(
                        text = "Wide backdrop displayed behind your profile header.",
                        fontSize = EchoTypeScale.minFontSize,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onAddBannerClick,
                    enabled = !isUploadingPhoto,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("studio_change_banner_btn")
                ) {
                    Text(if (bannerUrl.isBlank()) "Upload Banner" else "Change", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            if (bannerUrl.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(126.dp)
                        .clip(RoundedCornerShape(16.dp))
                ) {
                    AsyncImage(
                        model = rememberBoundedImageRequest(data = bannerUrl, width = 360.dp, height = 126.dp),
                        contentDescription = "Profile banner preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    IconButton(
                        onClick = onClearBanner,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .testTag("studio_clear_banner_btn")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .background(Color.Black.copy(alpha = 0.6f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Remove banner", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GridPhotoManageTile(
    photoUrl: String,
    index: Int,
    totalCount: Int,
    enabled: Boolean,
    onEdit: () -> Unit,
    onMakePrimary: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.82f)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .then(
                    if (index == 0) {
                        Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
                    } else Modifier
                )
                .clickable(enabled = enabled, onClick = onEdit)
                .testTag("studio_grid_photo_$index")
        ) {
            AsyncImage(
                model = rememberBoundedImageRequest(data = photoUrl, width = 120.dp, height = 150.dp),
                contentDescription = "Grid picture ${index + 1}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (index == 0) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.58f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = if (index == 0) "Main" else "#${index + 1}",
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .testTag("studio_delete_photo_$index")
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .background(Color.Black.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Remove photo", tint = Color.White, modifier = Modifier.size(13.dp))
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onMoveLeft,
                enabled = enabled && index > 0,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Move photo left", modifier = Modifier.size(18.dp))
            }
            if (index > 0) {
                IconButton(
                    onClick = onMakePrimary,
                    enabled = enabled,
                    modifier = Modifier.weight(1f).testTag("studio_make_primary_$index")
                ) {
                    Icon(Icons.Default.Star, contentDescription = "Set as main avatar", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                }
            } else {
                IconButton(
                    onClick = onEdit,
                    enabled = enabled,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit photo", modifier = Modifier.size(15.dp))
                }
            }
            IconButton(
                onClick = onMoveRight,
                enabled = enabled && index < totalCount - 1,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Move photo right", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
internal fun StudioVibeAndPrivacySection(
    audioPreviewTitle: String,
    onAudioPreviewSelect: (String) -> Unit,
    profileTracks: List<ProfileTrack>,
    musicVisibility: String,
    isEditingPlaylist: Boolean,
    onToggleEditPlaylist: () -> Unit,
    playingTrackId: String?,
    backgroundPlaybackEnabled: Boolean,
    onRemoveTrack: (ProfileTrack) -> Unit,
    onMoveTrack: (Int, Int) -> Unit,
    isPremium: Boolean,
    selectedAccentId: String?,
    onSelectAccent: (String) -> Unit,
    onSeePremium: () -> Unit,
    onOpenVisibilitySheet: () -> Unit,
    onOpenPublicPreview: () -> Unit,
    showPersonaSwitcher: Boolean,
    users: List<User>,
    currentUserId: String,
    onSelectPersona: (User) -> Unit
) {
    // 5-Second Audio Preview
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = echoAdaptiveSurfaceColor(AuroraGlassTint.VIOLET, MaterialTheme.colorScheme.surfaceContainerHigh),
        border = echoAdaptiveGlassBorder(AuroraGlassTint.VIOLET),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ESectionHeader(title = "5-Second Audio Intro")
            Text(
                text = "Plays softly when visitors tap the audio badge on your profile.",
                fontSize = EchoTypeScale.minFontSize,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AUDIO_PRESET_SNIPPETS, key = { it }) { snippet ->
                    val isSelected = audioPreviewTitle == snippet
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onAudioPreviewSelect(snippet) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                        else echoAdaptiveSurfaceColor(AuroraGlassTint.BLUE, MaterialTheme.colorScheme.surfaceVariant),
                        border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                        else echoAdaptiveGlassBorder(AuroraGlassTint.BLUE, width = 0.7.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Text(
                                text = snippet,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }

    if (profileTracks.isNotEmpty()) {
        OwnProfilePlaylistBlock(
            profileTracks = profileTracks,
            musicVisibility = musicVisibility,
            previewAsOthers = false,
            isEditingPlaylist = isEditingPlaylist,
            onToggleEditPlaylist = onToggleEditPlaylist,
            playingTrackId = playingTrackId,
            backgroundPlaybackEnabled = backgroundPlaybackEnabled,
            onRemoveTrack = onRemoveTrack,
            onMoveTrack = onMoveTrack
        )
    }

    ProfileAccentPicker(
        isPremium = isPremium,
        selectedAccentId = selectedAccentId,
        onSelectAccent = onSelectAccent,
        onSeePremium = onSeePremium
    )

    // Privacy & Discover preview controls
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surfaceContainerHigh),
        border = echoAdaptiveGlassBorder(AuroraGlassTint.CYAN),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ESectionHeader(title = "Visibility & Preview")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenVisibilitySheet,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("studio_tab_visibility_btn")
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tab Privacy", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = onOpenPublicPreview,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("studio_public_preview_btn")
                ) {
                    Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("View as Public", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    if (showPersonaSwitcher) {
        OwnProfilePersonaSwitcherCard(
            users = users,
            currentUserId = currentUserId,
            onSelectUser = onSelectPersona
        )
    }
}
