package co.znxdnd.echotalk.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import co.znxdnd.echotalk.data.identity.IdentityChangeRules
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.remote.ProfileIdentityLimits
import co.znxdnd.echotalk.data.remote.SupabaseConfig
import co.znxdnd.echotalk.data.remote.SupabaseSocialRepository
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.components.design.EPrimaryButton
import co.znxdnd.echotalk.ui.components.design.ESectionHeader
import co.znxdnd.echotalk.ui.components.discover.DiscoverProfileCard
import co.znxdnd.echotalk.ui.screens.profile.ProfileFieldLimits
import co.znxdnd.echotalk.ui.screens.profile.ProfileSaveState
import co.znxdnd.echotalk.ui.screens.profile.UsernameEditField
import co.znxdnd.echotalk.ui.screens.profile.UsernameRules
import co.znxdnd.echotalk.ui.screens.profile.changeMyUsernameRpc
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseLivingBackground
import co.znxdnd.echotalk.ui.theme.EchoTypeScale
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.auroraGlassBorder
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import co.znxdnd.echotalk.ui.theme.echoScaffoldContainerColor
import kotlinx.coroutines.launch

val PRESET_PHOTOS = listOf(
    "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=800&auto=format&fit=crop&q=80",
    "https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=800&auto=format&fit=crop&q=80",
    "https://images.unsplash.com/photo-1494790108377-be9c29b29330?w=800&auto=format&fit=crop&q=80",
    "https://images.unsplash.com/photo-1539571696357-5a69c17a67c6?w=800&auto=format&fit=crop&q=80",
    "https://images.unsplash.com/photo-1517841905240-472988babdf9?w=800&auto=format&fit=crop&q=80",
    "https://images.unsplash.com/photo-1524504388940-b1c1722653e1?w=800&auto=format&fit=crop&q=80",
    "https://images.unsplash.com/photo-1506794778202-cad84cf45f1d?w=800&auto=format&fit=crop&q=80"
)

val PRESET_BANNERS = listOf(
    "https://images.unsplash.com/photo-1518770660439-4636190af475?w=1200&auto=format&fit=crop&q=80",
    "https://images.unsplash.com/photo-1483728642387-6c3bdd6c93e5?w=1200&auto=format&fit=crop&q=80",
    "https://images.unsplash.com/photo-1502602898657-3e91760cbb34?w=1200&auto=format&fit=crop&q=80",
    "https://images.unsplash.com/photo-1516450360452-9312f5e86fc7?w=1200&auto=format&fit=crop&q=80",
    "https://images.unsplash.com/photo-1514525253161-7a46d19cd819?w=1200&auto=format&fit=crop&q=80"
)

val AUDIO_PRESET_SNIPPETS = listOf(
    "Ambient Sunset Cafe (5s)",
    "Analog Modular Synth Pulse (5s)",
    "Rain On Glass & Vinyl Lo-Fi (5s)",
    "Tokyo Neon Bass Beat (5s)",
    "Acoustic Guitar Reverie (5s)"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun EditProfileDialog(
    currentUser: User,
    repository: EchoTalkRepository,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val supabaseRepo = remember { SupabaseSocialRepository.getInstance() }
    val settings by repository.settings.collectAsState()

    var serverUser by remember { mutableStateOf(currentUser) }
    var name by remember { mutableStateOf(currentUser.name) }
    var handle by remember { mutableStateOf(currentUser.handle.removePrefix("@")) }
    var bio by remember { mutableStateOf(currentUser.bio) }
    var gender by remember { mutableStateOf(currentUser.gender) }
    var selectedAge by remember { mutableIntStateOf(currentUser.age.coerceIn(18, 99)) }
    var selectedCountryCode by remember {
        mutableStateOf(
            currentUser.countryCode.uppercase().takeIf { countryNameForCode(it) != null }.orEmpty()
        )
    }
    var bannerUrl by remember { mutableStateOf(currentUser.bannerUrl) }
    var audioPreviewTitle by remember { mutableStateOf(currentUser.audioPreviewTitle) }

    var ageChanged by remember { mutableStateOf(false) }
    var countryChanged by remember { mutableStateOf(false) }
    var identityLimits by remember { mutableStateOf<ProfileIdentityLimits?>(null) }
    var limitsReadSucceeded by remember { mutableStateOf(false) }
    var isRefreshingServer by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var profileSaveState by remember { mutableStateOf<ProfileSaveState>(ProfileSaveState.Idle) }
    var saveErrorMessage by remember { mutableStateOf<String?>(null) }
    var postCountryChangeNotice by remember { mutableStateOf<String?>(null) }

    var showAgeConfirmDialog by remember { mutableStateOf(false) }
    var showAgePickerDialog by remember { mutableStateOf(false) }
    var showCountryConfirmDialog by remember { mutableStateOf(false) }
    var showCountryPickerDialog by remember { mutableStateOf(false) }

    // Photos list (up to 6)
    val photos = remember {
        mutableStateListOf<String>().apply {
            if (currentUser.photos.isNotEmpty()) {
                addAll(currentUser.photos)
            } else if (currentUser.avatarUrl.isNotBlank()) {
                add(currentUser.avatarUrl)
            }
        }
    }
    var isUploadingPhoto by remember { mutableStateOf(false) }

    // Refresh profile & identity limits from server before editing so values are authoritative.
    LaunchedEffect(currentUser.id) {
        val canQueryCloud = SupabaseConfig.isConfigured && supabaseRepo.currentUid() != null
        if (!canQueryCloud) return@LaunchedEffect
        isRefreshingServer = true
        val refreshedProfile = supabaseRepo.fetchCurrentProfile().getOrNull()
        val limitsResult = supabaseRepo.fetchProfileIdentityLimits()
        if (refreshedProfile != null) {
            serverUser = refreshedProfile
            repository.setAuthoritativeCurrentUser(refreshedProfile)
            name = refreshedProfile.name
            handle = refreshedProfile.handle.removePrefix("@")
            bio = refreshedProfile.bio
            gender = refreshedProfile.gender
            bannerUrl = refreshedProfile.bannerUrl
            audioPreviewTitle = refreshedProfile.audioPreviewTitle
            photos.clear()
            if (refreshedProfile.photos.isNotEmpty()) {
                photos.addAll(refreshedProfile.photos)
            } else if (refreshedProfile.avatarUrl.isNotBlank()) {
                photos.add(refreshedProfile.avatarUrl)
            }
            if (!ageChanged) {
                selectedAge = refreshedProfile.age.coerceIn(18, 99)
            }
            if (!countryChanged) {
                selectedCountryCode = refreshedProfile.countryCode.uppercase()
                    .takeIf { countryNameForCode(it) != null }
                    .orEmpty()
            }
        }
        limitsResult.onSuccess { limits ->
            identityLimits = limits
            limitsReadSucceeded = limits != null
        }.onFailure {
            limitsReadSucceeded = false
        }
        isRefreshingServer = false
    }

    val isAgeSetOnServer = identityLimits?.isAgeSet ?: serverUser.ageDeclared
    val ageChangesUsed = identityLimits?.ageChangeCount ?: 0
    val canEditAge = IdentityChangeRules.canEdit(isAgeSetOnServer, ageChangesUsed)
    val ageHelperText = IdentityChangeRules.helperText(isAgeSetOnServer, ageChangesUsed)
    val isCountrySetOnServer = identityLimits?.isCountrySet ?: serverUser.countryDeclared
    val countryChangesUsed = identityLimits?.countryChangeCount ?: 0
    val canEditCountry = IdentityChangeRules.canEdit(isCountrySetOnServer, countryChangesUsed)
    val countryHelperText = IdentityChangeRules.helperText(isCountrySetOnServer, countryChangesUsed)

    var uploadProgressText by remember { mutableStateOf<String?>(null) }
    var editingPhotoIndex by remember { mutableStateOf<Int?>(null) }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(6)
    ) { uris ->
        val availableSlots = (6 - photos.size).coerceAtLeast(0)
        val chosen = uris.take(availableSlots)
        if (chosen.isNotEmpty()) {
            isUploadingPhoto = true
            scope.launch {
                var added = 0
                var lastErr: String? = null
                try {
                    chosen.forEachIndexed { idx, uri ->
                        uploadProgressText = "Uploading ${idx + 1}/${chosen.size}..."
                        val slotTag = if (photos.isEmpty()) "avatar" else "carousel_${photos.size}"
                        val res = supabaseRepo.uploadCompressedProfileImage(
                            context = context,
                            uri = uri,
                            folderTag = slotTag
                        )
                        res.onSuccess { publicUrl ->
                            if (photos.size < 6) {
                                photos.add(publicUrl)
                                added++
                            }
                        }.onFailure { err ->
                            lastErr = err.message?.takeIf { it.isNotBlank() } ?: "Photo upload failed."
                        }
                    }
                } finally {
                    isUploadingPhoto = false
                    uploadProgressText = null
                }
                if (added > 0) {
                    val label = if (added == 1) "Photo uploaded!" else "$added photos uploaded!"
                    Toast.makeText(context, label, Toast.LENGTH_SHORT).show()
                }
                if (lastErr != null) {
                    Toast.makeText(context, lastErr ?: "Photo upload failed.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // Live 'View as Public' Toggle
    var isPublicPreviewOn by remember { mutableStateOf(false) }

    val derivedCountryName = countryNameForCode(selectedCountryCode) ?: ""
    val previewUser = remember(
        serverUser,
        name,
        handle,
        bio,
        gender,
        selectedAge,
        selectedCountryCode,
        derivedCountryName,
        isAgeSetOnServer,
        isCountrySetOnServer,
        ageChanged,
        countryChanged,
        photos.toList(),
        bannerUrl,
        audioPreviewTitle
    ) {
        serverUser.copy(
            name = name.ifBlank { "You" },
            handle = "@$handle",
            bio = bio,
            gender = gender,
            age = selectedAge,
            ageDeclared = isAgeSetOnServer || ageChanged,
            country = derivedCountryName.ifBlank { "Global" },
            countryCode = selectedCountryCode.ifBlank { "GL" },
            countryDeclared = isCountrySetOnServer || countryChanged,
            countryVerification = if (countryChanged) "none" else serverUser.countryVerification,
            avatarUrl = photos.firstOrNull() ?: serverUser.avatarUrl,
            photos = photos.toList(),
            bannerUrl = bannerUrl,
            audioPreviewTitle = audioPreviewTitle
        )
    }

    val targetEditIdx = editingPhotoIndex
    if (targetEditIdx != null && targetEditIdx in photos.indices) {
        co.znxdnd.echotalk.ui.screens.editor.EditorScreenDialog(
            initialUri = android.net.Uri.parse(photos[targetEditIdx]),
            mediaKind = co.znxdnd.echotalk.data.editor.EditorMediaKind.PHOTO,
            purpose = "profile",
            primaryActionLabel = "Save Edit",
            onExportComplete = { renderedPath, _, _ ->
                editingPhotoIndex = null
                isUploadingPhoto = true
                uploadProgressText = "Saving edit..."
                scope.launch {
                    try {
                        val editTag = if (targetEditIdx == 0) "avatar" else "carousel_${targetEditIdx}_edit"
                        val res = supabaseRepo.uploadCompressedProfileImage(
                            context = context,
                            uri = android.net.Uri.fromFile(java.io.File(renderedPath)),
                            folderTag = editTag
                        )
                        res.onSuccess { publicUrl ->
                            if (targetEditIdx in photos.indices) {
                                photos[targetEditIdx] = publicUrl
                            }
                            Toast.makeText(context, "Photo updated!", Toast.LENGTH_SHORT).show()
                        }.onFailure { err ->
                            Toast.makeText(context, err.message ?: "Could not update photo. Previous photo kept.", Toast.LENGTH_LONG).show()
                        }
                    } finally {
                        isUploadingPhoto = false
                        uploadProgressText = null
                    }
                }
            },
            onDismiss = { editingPhotoIndex = null }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val isAuroraPulse = ThemeManager.colors.isAuroraPulse
        Box(modifier = Modifier.fillMaxSize()) {
            if (isAuroraPulse) {
                AuroraPulseLivingBackground(modifier = Modifier.matchParentSize())
            }
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = echoScaffoldContainerColor()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    // Header Bar with Live Preview & Save Buttons
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surface),
                        border = if (isAuroraPulse) auroraGlassBorder(1f, AuroraGlassTint.CYAN) else null,
                        tonalElevation = if (isAuroraPulse) 0.dp else 4.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("edit_profile_close_button")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close")
                            }

                            Text(
                                text = if (isPublicPreviewOn) "Public Preview" else "Edit Profile",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                // View as Public Toggle Button
                                IconButton(
                                    onClick = { isPublicPreviewOn = !isPublicPreviewOn },
                                    colors = IconButtonDefaults.iconButtonColors(
                                        containerColor = if (isPublicPreviewOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                                    ),
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isPublicPreviewOn) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "View as Public",
                                        tint = if (isPublicPreviewOn) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (!postCountryChangeNotice.isNullOrBlank()) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .testTag("edit_profile_country_verification_notice"),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = postCountryChangeNotice!!,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onDismiss) {
                                    Text("Done", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    if (!saveErrorMessage.isNullOrBlank()) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .testTag("edit_profile_error_banner"),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = saveErrorMessage!!,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }

                    if (isPublicPreviewOn) {
                        // Live 'View as Public' Discover & Profile Card Preview
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.widthIn(max = 280.dp)
                            ) {
                                Text(
                                    text = "How your card appears in Discover:",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                DiscoverProfileCard(
                                    user = previewUser,
                                    onCardClick = {},
                                    onLikeClick = {},
                                    onAddFriendClick = {},
                                    onChallengeClick = {}
                                )

                                Button(
                                    onClick = { isPublicPreviewOn = false },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Back to Edit Mode")
                                }
                            }
                        }
                    } else {
                        // Form Editor
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            contentPadding = PaddingValues(vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            // 1. Photo Carousel Manager (up to 6 photos, reorder/set thumbnail)
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ESectionHeader(title = "Photo Carousel (${photos.size}/6)")
                                    Text(
                                        text = "First photo is primary thumbnail",
                                        fontSize = EchoTypeScale.minFontSize,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        itemsIndexed(photos, key = { index, photoUrl -> "${index}_$photoUrl" }) { index, photoUrl ->
                                            Box(
                                                modifier = Modifier
                                                    .size(90.dp, 120.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                                    .clickable(enabled = !isUploadingPhoto) {
                                                        editingPhotoIndex = index
                                                    }
                                            ) {
                                                AsyncImage(
                                                    model = rememberBoundedImageRequest(
                                                        data = photoUrl,
                                                        width = 90.dp,
                                                        height = 120.dp
                                                    ),
                                                    contentDescription = "Photo $index (tap to edit)",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )

                                                // Primary Badge on First Item
                                                if (index == 0) {
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.BottomStart)
                                                            .padding(4.dp)
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .background(MaterialTheme.colorScheme.primary)
                                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                                    ) {
                                                        Text("Primary", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                                    }
                                                } else {
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.BottomStart)
                                                            .padding(4.dp)
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .background(Color(0x99000000))
                                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                                    ) {
                                                        Text("Edit", fontSize = 8.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                                                    }
                                                }

                                                // Remove Photo Button (48dp touch target, compact inner visual)
                                                IconButton(
                                                    onClick = {
                                                        if (photos.size > 1) {
                                                            photos.removeAt(index)
                                                        } else {
                                                            Toast.makeText(context, "Must keep at least 1 photo", Toast.LENGTH_SHORT).show()
                                                        }
                                                    },
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .size(48.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(24.dp)
                                                            .background(Color(0x99000000), CircleShape),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(Icons.Default.Close, contentDescription = "Delete photo", tint = Color.White, modifier = Modifier.size(14.dp))
                                                    }
                                                }
                                            }
                                        }

                                        // Add Photo from Gallery (Photo Picker) & Presets
                                        if (photos.size < 6) {
                                            item {
                                                Surface(
                                                    modifier = Modifier
                                                        .size(90.dp, 120.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .clickable(enabled = !isUploadingPhoto) {
                                                            galleryPicker.launch(
                                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                            )
                                                        },
                                                    shape = RoundedCornerShape(14.dp),
                                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                                ) {
                                                    Column(
                                                        modifier = Modifier.fillMaxSize(),
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.Center
                                                    ) {
                                                        if (isUploadingPhoto) {
                                                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                                        } else {
                                                            Icon(Icons.Default.PhotoLibrary, contentDescription = "Gallery", tint = MaterialTheme.colorScheme.primary)
                                                        }
                                                        Spacer(modifier = Modifier.height(4.dp))
                                                        Text(
                                                            text = uploadProgressText ?: if (isUploadingPhoto) "Uploading" else "Gallery +",
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.primary
                                                        )
                                                    }
                                                }
                                            }
                                            item {
                                                Surface(
                                                    modifier = Modifier
                                                        .size(90.dp, 120.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .clickable {
                                                            val nextPhoto = PRESET_PHOTOS.firstOrNull { it !in photos } ?: PRESET_PHOTOS.random()
                                                            photos.add(nextPhoto)
                                                        },
                                                    shape = RoundedCornerShape(14.dp),
                                                    color = echoAdaptiveSurfaceColor(AuroraGlassTint.BLUE, MaterialTheme.colorScheme.surfaceContainerHigh),
                                                    border = if (isAuroraPulse) auroraGlassBorder(1f, AuroraGlassTint.BLUE) else null
                                                ) {
                                                    Column(
                                                        modifier = Modifier.fillMaxSize(),
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.Center
                                                    ) {
                                                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Add Preset", tint = MaterialTheme.colorScheme.primary)
                                                        Spacer(modifier = Modifier.height(4.dp))
                                                        Text("+ Preset", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // 2. Banner Customization
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ESectionHeader(title = "Profile Banner Header")

                                    if (bannerUrl.isNotBlank()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(110.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                        ) {
                                            AsyncImage(
                                                model = rememberBoundedImageRequest(
                                                    data = bannerUrl,
                                                    width = 320.dp,
                                                    height = 110.dp
                                                ),
                                                contentDescription = "Active Banner",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }

                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(PRESET_BANNERS, key = { it }) { banner ->
                                            Box(
                                                modifier = Modifier
                                                    .size(80.dp, 50.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { bannerUrl = banner }
                                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                            ) {
                                                AsyncImage(
                                                    model = rememberBoundedImageRequest(
                                                        data = banner,
                                                        width = 80.dp,
                                                        height = 50.dp
                                                    ),
                                                    contentDescription = "Preset banner",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 3. Audio Preview Snippet (5-Second voice / music teaser)
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ESectionHeader(title = "5-Second Audio Preview")
                                    Text(
                                        text = "Visitors can tap play when viewing your profile carousel.",
                                        fontSize = EchoTypeScale.minFontSize,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(AUDIO_PRESET_SNIPPETS, key = { it }) { snippet ->
                                            val isSelected = audioPreviewTitle == snippet
                                            Surface(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable { audioPreviewTitle = snippet },
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                                else echoAdaptiveSurfaceColor(AuroraGlassTint.VIOLET, MaterialTheme.colorScheme.surfaceContainerHigh)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(Icons.Default.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                                    Text(
                                                        text = snippet,
                                                        fontSize = 11.sp,
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // 4. Personal Information Stack
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    ESectionHeader(title = "Personal Information")

                                    val nameRequester = remember { BringIntoViewRequester() }
                                    val handleRequester = remember { BringIntoViewRequester() }
                                    val bioRequester = remember { BringIntoViewRequester() }

                                    OutlinedTextField(
                                        value = name,
                                        onValueChange = { name = it.take(ProfileFieldLimits.MAX_DISPLAY_NAME) },
                                        label = { Text("Display Name") },
                                        supportingText = { Text("${name.length}/${ProfileFieldLimits.MAX_DISPLAY_NAME}") },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .bringIntoViewRequester(nameRequester)
                                            .onFocusChanged { if (it.isFocused) scope.launch { nameRequester.bringIntoView() } },
                                        shape = RoundedCornerShape(14.dp),
                                        singleLine = true
                                    )

                                    UsernameEditField(
                                        currentUsername = serverUser.handle,
                                        value = handle,
                                        onValueChange = { handle = it },
                                        usernameChangedAtIso = serverUser.usernameChangedAt,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .bringIntoViewRequester(handleRequester)
                                            .onFocusChanged { if (it.isFocused) scope.launch { handleRequester.bringIntoView() } }
                                    )

                                    OutlinedTextField(
                                        value = bio,
                                        onValueChange = { bio = it.take(ProfileFieldLimits.MAX_BIO) },
                                        label = { Text("Bio (Describe your audio passions & vibe)") },
                                        supportingText = { Text("${bio.length}/${ProfileFieldLimits.MAX_BIO}") },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .bringIntoViewRequester(bioRequester)
                                            .onFocusChanged { if (it.isFocused) scope.launch { bioRequester.bringIntoView() } },
                                        shape = RoundedCornerShape(14.dp),
                                        maxLines = 4
                                    )

                                    // Gender Selector
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Gender", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            listOf("Male", "Female", "Non-Binary").forEach { g ->
                                                val isSelected = gender.equals(g, ignoreCase = true)
                                                FilterChip(
                                                    selected = isSelected,
                                                    onClick = { gender = g },
                                                    label = { Text(g, fontSize = 11.sp) }
                                                )
                                            }
                                        }
                                    }

                                    // Age Row (server-verified limits & 18-99 picker)
                                    IdentityFieldRow(
                                        title = if (!isAgeSetOnServer && !ageChanged) {
                                            "Age: Not set"
                                        } else {
                                            "Age: $selectedAge"
                                        },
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
                                        onActionClick = {
                                            if (isAgeSetOnServer) {
                                                showAgeConfirmDialog = true
                                            } else {
                                                showAgePickerDialog = true
                                            }
                                        },
                                        rowTag = "edit_profile_age_row",
                                        actionTag = "edit_profile_age_action"
                                    )

                                    // Country Row (server-verified limits & searchable list)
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
                                        onActionClick = {
                                            if (isCountrySetOnServer) {
                                                showCountryConfirmDialog = true
                                            } else {
                                                showCountryPickerDialog = true
                                            }
                                        },
                                        rowTag = "edit_profile_country_row",
                                        actionTag = "edit_profile_country_action"
                                    )
                                }
                            }
                        }
                    }

                    // Sticky bottom Save bar (always reachable with keyboard or scrolling)
                    if (!isPublicPreviewOn) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_profile_sticky_save_bar"),
                            color = echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surface),
                            tonalElevation = if (isAuroraPulse) 0.dp else 4.dp,
                            border = if (isAuroraPulse) auroraGlassBorder(1f, AuroraGlassTint.CYAN) else null
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                EPrimaryButton(
                                    text = if (isSaving) "Saving..." else "Save",
                                    enabled = !isSaving && !isRefreshingServer,
                                    isLoading = isSaving,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("edit_profile_save_button"),
                                    onClick = {
                                        if (isSaving) return@EPrimaryButton
                                        saveErrorMessage = null
                                        val didChangeCountry = countryChanged &&
                                            selectedCountryCode.isNotBlank() &&
                                            (!isCountrySetOnServer || !selectedCountryCode.equals(serverUser.countryCode, ignoreCase = true))
                                        val didChangeAge = ageChanged &&
                                            (!isAgeSetOnServer || selectedAge != serverUser.age)
                                        val nextUsername = UsernameRules.normalize(handle)
                                        val prevUsername = UsernameRules.normalize(serverUser.handle)
                                        val didChangeUsername = nextUsername.isNotBlank() && nextUsername != prevUsername
                                        if (didChangeUsername && !UsernameRules.isValidFormat(nextUsername)) {
                                            saveErrorMessage = "Use 3–24 lowercase letters, numbers, or underscores."
                                            profileSaveState = ProfileSaveState.Failed(saveErrorMessage.orEmpty())
                                            return@EPrimaryButton
                                        }
                                        if (didChangeUsername && !UsernameRules.canChangeNow(serverUser.usernameChangedAt)) {
                                            val daysLeft = UsernameRules.cooldownDaysRemaining(serverUser.usernameChangedAt)
                                            saveErrorMessage = "You can change your username again in $daysLeft days."
                                            profileSaveState = ProfileSaveState.Failed(saveErrorMessage.orEmpty())
                                            return@EPrimaryButton
                                        }
                                        val draftUser = serverUser.copy(
                                            name = name.trim().take(ProfileFieldLimits.MAX_DISPLAY_NAME).ifBlank { serverUser.name },
                                            handle = "@" + nextUsername.ifBlank { prevUsername.ifBlank { "echotalker" } },
                                            bio = bio.trim().take(ProfileFieldLimits.MAX_BIO),
                                            gender = gender,
                                            age = if (didChangeAge) selectedAge else serverUser.age,
                                            ageDeclared = serverUser.ageDeclared || didChangeAge,
                                            country = if (didChangeCountry) (countryNameForCode(selectedCountryCode) ?: serverUser.country) else serverUser.country,
                                            countryCode = if (didChangeCountry) selectedCountryCode else serverUser.countryCode,
                                            countryDeclared = serverUser.countryDeclared || didChangeCountry,
                                            countryVerification = if (didChangeCountry) "none" else serverUser.countryVerification,
                                            photos = if (photos.isNotEmpty()) photos.toList() else listOf(serverUser.avatarUrl).filter { it.isNotBlank() },
                                            avatarUrl = photos.firstOrNull() ?: serverUser.avatarUrl,
                                            bannerUrl = bannerUrl,
                                            audioPreviewTitle = audioPreviewTitle,
                                            usernameChangedAt = if (didChangeUsername) {
                                                java.time.Instant.now().toString()
                                            } else {
                                                serverUser.usernameChangedAt
                                            }
                                        )

                                        val canSaveCloud = SupabaseConfig.isConfigured &&
                                            supabaseRepo.currentUid() != null &&
                                            !repository.isPreSignInPreviewSession.value
                                        if (!canSaveCloud) {
                                            if (didChangeAge && selectedAge !in 18..120) {
                                                saveErrorMessage = SupabaseSocialRepository.mapIdentitySaveErrorMessage("Age must be between 18 and 120")
                                                profileSaveState = ProfileSaveState.Failed(saveErrorMessage.orEmpty())
                                                return@EPrimaryButton
                                            }
                                            if (didChangeCountry && countryNameForCode(selectedCountryCode) == null) {
                                                saveErrorMessage = SupabaseSocialRepository.mapIdentitySaveErrorMessage("Country code must be two letters")
                                                profileSaveState = ProfileSaveState.Failed(saveErrorMessage.orEmpty())
                                                return@EPrimaryButton
                                            }
                                            repository.setAuthoritativeCurrentUser(draftUser)
                                            serverUser = draftUser
                                            ageChanged = false
                                            countryChanged = false
                                            profileSaveState = ProfileSaveState.Saved
                                            if (didChangeCountry) {
                                                postCountryChangeNotice = "Verification starts again for your new country."
                                            } else {
                                                Toast.makeText(context, "Profile updated.", Toast.LENGTH_SHORT).show()
                                                onDismiss()
                                            }
                                            return@EPrimaryButton
                                        }

                                        isSaving = true
                                        profileSaveState = ProfileSaveState.Saving
                                        scope.launch {
                                            if (didChangeUsername) {
                                                val usernameResult = changeMyUsernameRpc(nextUsername)
                                                if (usernameResult.isFailure) {
                                                    val msg = usernameResult.exceptionOrNull()?.message
                                                        ?: "Could not update username."
                                                    isSaving = false
                                                    saveErrorMessage = msg
                                                    profileSaveState = ProfileSaveState.Failed(msg)
                                                    return@launch
                                                }
                                            }
                                            val result = supabaseRepo.saveProfileEdits(
                                                user = draftUser,
                                                settings = settings,
                                                changedAge = if (didChangeAge) selectedAge else null,
                                                changedCountryCode = if (didChangeCountry) selectedCountryCode else null
                                            )
                                            result.onSuccess { savedFromServer ->
                                                val resolvedUser = (savedFromServer ?: draftUser).copy(
                                                    photos = savedFromServer?.photos?.ifEmpty { draftUser.photos } ?: draftUser.photos,
                                                    avatarUrl = savedFromServer?.avatarUrl?.ifBlank { draftUser.avatarUrl } ?: draftUser.avatarUrl,
                                                    usernameChangedAt = savedFromServer?.usernameChangedAt ?: draftUser.usernameChangedAt
                                                )
                                                repository.setAuthoritativeCurrentUser(resolvedUser)
                                                serverUser = resolvedUser
                                                ageChanged = false
                                                countryChanged = false
                                                supabaseRepo.fetchProfileIdentityLimits().onSuccess { updatedLimits ->
                                                    identityLimits = updatedLimits
                                                    limitsReadSucceeded = updatedLimits != null
                                                }
                                                isSaving = false
                                                profileSaveState = ProfileSaveState.Saved
                                                if (didChangeCountry) {
                                                    postCountryChangeNotice = "Verification starts again for your new country."
                                                } else {
                                                    Toast.makeText(context, "Profile updated.", Toast.LENGTH_SHORT).show()
                                                    onDismiss()
                                                }
                                            }.onFailure { err ->
                                                isSaving = false
                                                val msg = IdentityChangeRules.errorMessage(err.message)
                                                    ?: SupabaseSocialRepository.mapIdentitySaveError(err)
                                                saveErrorMessage = msg
                                                profileSaveState = ProfileSaveState.Failed(msg)
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAgeConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showAgeConfirmDialog = false },
            title = { Text("Change age", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "You can change your age 1 time. After that it is locked. Every change is recorded.",
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAgeConfirmDialog = false
                        showAgePickerDialog = true
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("age_change_confirm_button")
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAgeConfirmDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showAgePickerDialog) {
        AgePickerDialog(
            initialAge = selectedAge,
            onSelectAge = { picked ->
                selectedAge = picked
                ageChanged = true
                saveErrorMessage = null
                showAgePickerDialog = false
            },
            onDismiss = { showAgePickerDialog = false }
        )
    }

    if (showCountryConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showCountryConfirmDialog = false },
            title = { Text("Change country", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "You can change your country 1 time. After that it is locked. Every change is recorded.",
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCountryConfirmDialog = false
                        showCountryPickerDialog = true
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("country_change_confirm_button")
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showCountryConfirmDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showCountryPickerDialog) {
        SearchableCountryPickerDialog(
            selectedCode = selectedCountryCode,
            onSelectCountry = { option ->
                selectedCountryCode = option.code
                countryChanged = true
                saveErrorMessage = null
                postCountryChangeNotice = null
                showCountryPickerDialog = false
            },
            onDismiss = { showCountryPickerDialog = false }
        )
    }
}

@Composable
private fun IdentityFieldRow(
    title: String,
    subtitle: String?,
    actionLabel: String?,
    showSupportButton: Boolean = false,
    onSupportClick: () -> Unit = {},
    onActionClick: () -> Unit,
    rowTag: String,
    actionTag: String
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(rowTag),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (!actionLabel.isNullOrBlank()) {
                OutlinedButton(
                    onClick = onActionClick,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(actionTag)
                ) {
                    Text(actionLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            } else if (showSupportButton) {
                TextButton(
                    onClick = onSupportClick,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${actionTag}_support")
                ) {
                    Text("Contact support", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun AgePickerDialog(
    initialAge: Int,
    onSelectAge: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val ages = remember { (18..99).toList() }
    var currentSelection by remember { mutableIntStateOf(initialAge.coerceIn(18, 99)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select your age", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp)
                    .testTag("age_picker_list"),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(ages, key = { it }) { option ->
                    val isSelected = option == currentSelection
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { currentSelection = option },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$option",
                                fontSize = 15.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSelectAge(currentSelection) },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Select")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun SearchableCountryPickerDialog(
    selectedCode: String,
    onSelectCountry: (CountryOption) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val matches = remember(query) { searchCountries(query) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select your country", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search country...") },
                    singleLine = true,
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("country_picker_search_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .testTag("country_picker_list"),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(matches, key = { it.code }) { option ->
                        val isSelected = option.code.equals(selectedCode, ignoreCase = true)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectCountry(option) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${option.flag}  ${option.name}",
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = option.code,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

