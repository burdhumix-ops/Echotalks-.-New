package co.znxdnd.echotalk.ui.screens.profile

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.identity.IdentityChangeRules
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.remote.ProfileIdentityLimits
import co.znxdnd.echotalk.data.remote.SupabaseConfig
import co.znxdnd.echotalk.data.remote.SupabaseSocialRepository
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.components.AgePickerDialog
import co.znxdnd.echotalk.ui.components.SearchableCountryPickerDialog
import co.znxdnd.echotalk.ui.components.countryNameForCode
import co.znxdnd.echotalk.ui.components.design.EPrimaryButton
import co.znxdnd.echotalk.ui.components.discover.DiscoverProfileCard
import co.znxdnd.echotalk.ui.components.profile.QuestionCardsSection
import co.znxdnd.echotalk.ui.screens.editor.EditorScreenDialog
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.echoAdaptiveGlassBorder
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import co.znxdnd.echotalk.ui.theme.echoScaffoldContainerColor
import co.znxdnd.echotalk.utils.EchoHapticManager
import co.znxdnd.echotalk.utils.EchoHaptics
import kotlinx.coroutines.launch
import java.io.File

/**
 * Organized, multi-page Edit Profile Studio connected directly from ProfileScreen.
 * Houses 4 focused sub-pages: Identity & Bio, Photos & Grid, Profile Questions, and Sound & Privacy.
 */
@Composable
fun EditProfileStudioPage(
    currentUser: User,
    users: List<User>,
    repository: EchoTalkRepository,
    initialTab: EditStudioTab = EditStudioTab.IDENTITY_BIO,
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
    showPersonaSwitcher: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val supabaseRepo = remember { SupabaseSocialRepository.getInstance() }
    val settings by repository.settings.collectAsState()

    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var isPublicPreviewOn by remember { mutableStateOf(false) }

    BackHandler {
        if (isPublicPreviewOn) {
            isPublicPreviewOn = false
        } else {
            onBack()
        }
    }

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
    var isRefreshingServer by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var saveErrorMessage by remember { mutableStateOf<String?>(null) }
    var postCountryChangeNotice by remember { mutableStateOf<String?>(null) }

    var showAgeConfirmDialog by remember { mutableStateOf(false) }
    var showAgePickerDialog by remember { mutableStateOf(false) }
    var showCountryConfirmDialog by remember { mutableStateOf(false) }
    var showCountryPickerDialog by remember { mutableStateOf(false) }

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
    var uploadProgressText by remember { mutableStateOf<String?>(null) }
    var editingPhotoIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(currentUser.id) {
        val canQueryCloud = SupabaseConfig.isConfigured && supabaseRepo.currentUid() != null
        if (!canQueryCloud) return@LaunchedEffect
        isRefreshingServer = true
        val refreshed = supabaseRepo.fetchCurrentProfile().getOrNull()
        val limits = supabaseRepo.fetchProfileIdentityLimits().getOrNull()
        if (refreshed != null) {
            serverUser = refreshed
            repository.setAuthoritativeCurrentUser(refreshed)
            name = refreshed.name
            handle = refreshed.handle.removePrefix("@")
            bio = refreshed.bio
            gender = refreshed.gender
            bannerUrl = refreshed.bannerUrl
            audioPreviewTitle = refreshed.audioPreviewTitle
            photos.clear()
            if (refreshed.photos.isNotEmpty()) {
                photos.addAll(refreshed.photos)
            } else if (refreshed.avatarUrl.isNotBlank()) {
                photos.add(refreshed.avatarUrl)
            }
            if (!ageChanged) selectedAge = refreshed.age.coerceIn(18, 99)
            if (!countryChanged) {
                selectedCountryCode = refreshed.countryCode.uppercase()
                    .takeIf { countryNameForCode(it) != null }
                    .orEmpty()
            }
        }
        identityLimits = limits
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
                        supabaseRepo.uploadCompressedProfileImage(context, uri, slotTag)
                            .onSuccess { publicUrl ->
                                if (photos.size < 6) {
                                    photos.add(publicUrl)
                                    added++
                                }
                            }
                            .onFailure { err ->
                                lastErr = err.message?.takeIf { it.isNotBlank() } ?: "Photo upload failed."
                            }
                    }
                } finally {
                    isUploadingPhoto = false
                    uploadProgressText = null
                }
                if (added > 0) {
                    Toast.makeText(context, if (added == 1) "Photo uploaded!" else "$added photos uploaded!", Toast.LENGTH_SHORT).show()
                }
                if (lastErr != null) {
                    Toast.makeText(context, lastErr, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val bannerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isUploadingPhoto = true
            uploadProgressText = "Uploading banner..."
            scope.launch {
                try {
                    supabaseRepo.uploadCompressedProfileImage(context, uri, "banner")
                        .onSuccess { publicUrl ->
                            bannerUrl = publicUrl
                            Toast.makeText(context, "Banner ready!", Toast.LENGTH_SHORT).show()
                        }
                        .onFailure { err ->
                            Toast.makeText(context, err.message ?: "Banner upload failed.", Toast.LENGTH_LONG).show()
                        }
                } finally {
                    isUploadingPhoto = false
                    uploadProgressText = null
                }
            }
        }
    }

    val targetEditIdx = editingPhotoIndex
    if (targetEditIdx != null && targetEditIdx in photos.indices) {
        EditorScreenDialog(
            initialUri = Uri.parse(photos[targetEditIdx]),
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
                        supabaseRepo.uploadCompressedProfileImage(context, Uri.fromFile(File(renderedPath)), editTag)
                            .onSuccess { publicUrl ->
                                if (targetEditIdx in photos.indices) photos[targetEditIdx] = publicUrl
                                Toast.makeText(context, "Photo updated!", Toast.LENGTH_SHORT).show()
                            }
                            .onFailure { err ->
                                Toast.makeText(context, err.message ?: "Could not update photo.", Toast.LENGTH_LONG).show()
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

    fun performSave(closeOnSuccess: Boolean) {
        if (isSaving || isRefreshingServer) return
        saveErrorMessage = null
        val didChangeCountry = countryChanged &&
            selectedCountryCode.isNotBlank() &&
            (!isCountrySetOnServer || !selectedCountryCode.equals(serverUser.countryCode, ignoreCase = true))
        val didChangeAge = ageChanged && (!isAgeSetOnServer || selectedAge != serverUser.age)
        val nextUsername = UsernameRules.normalize(handle)
        val prevUsername = UsernameRules.normalize(serverUser.handle)
        val didChangeUsername = nextUsername.isNotBlank() && nextUsername != prevUsername

        if (didChangeUsername && !UsernameRules.isValidFormat(nextUsername)) {
            saveErrorMessage = "Use 3–24 lowercase letters, numbers, or underscores."
            return
        }
        if (didChangeUsername && !UsernameRules.canChangeNow(serverUser.usernameChangedAt)) {
            val daysLeft = UsernameRules.cooldownDaysRemaining(serverUser.usernameChangedAt)
            saveErrorMessage = "You can change your username again in $daysLeft days."
            return
        }

        val draftUser = serverUser.copy(
            name = name.trim().take(ProfileFieldLimits.MAX_DISPLAY_NAME).ifBlank { serverUser.name },
            handle = nextUsername.ifBlank { prevUsername }.takeIf { it.isNotBlank() }?.let { "@$it" }.orEmpty(),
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
            usernameChangedAt = if (didChangeUsername) java.time.Instant.now().toString() else serverUser.usernameChangedAt
        )

        val canSaveCloud = SupabaseConfig.isConfigured &&
            supabaseRepo.currentUid() != null &&
            !repository.isPreSignInPreviewSession.value
        if (!canSaveCloud) {
            if (didChangeAge && selectedAge !in 18..120) {
                saveErrorMessage = SupabaseSocialRepository.mapIdentitySaveErrorMessage("Age must be between 18 and 120")
                return
            }
            if (didChangeCountry && countryNameForCode(selectedCountryCode) == null) {
                saveErrorMessage = SupabaseSocialRepository.mapIdentitySaveErrorMessage("Country code must be two letters")
                return
            }
            repository.setAuthoritativeCurrentUser(draftUser)
            serverUser = draftUser
            ageChanged = false
            countryChanged = false
            if (didChangeCountry) {
                postCountryChangeNotice = "Verification starts again for your new country."
            } else {
                Toast.makeText(context, "Profile updated.", Toast.LENGTH_SHORT).show()
                if (closeOnSuccess) onBack()
            }
            return
        }

        isSaving = true
        scope.launch {
            if (didChangeUsername) {
                val usernameResult = changeMyUsernameRpc(nextUsername)
                if (usernameResult.isFailure) {
                    isSaving = false
                    saveErrorMessage = usernameResult.exceptionOrNull()?.message ?: "Could not update username."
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
                val resolved = (savedFromServer ?: draftUser).copy(
                    photos = savedFromServer?.photos?.ifEmpty { draftUser.photos } ?: draftUser.photos,
                    avatarUrl = savedFromServer?.avatarUrl?.ifBlank { draftUser.avatarUrl } ?: draftUser.avatarUrl,
                    usernameChangedAt = savedFromServer?.usernameChangedAt ?: draftUser.usernameChangedAt
                )
                repository.setAuthoritativeCurrentUser(resolved)
                serverUser = resolved
                ageChanged = false
                countryChanged = false
                supabaseRepo.fetchProfileIdentityLimits().onSuccess { identityLimits = it }
                isSaving = false
                if (didChangeCountry) {
                    postCountryChangeNotice = "Verification starts again for your new country."
                } else {
                    Toast.makeText(context, "Profile updated.", Toast.LENGTH_SHORT).show()
                    if (closeOnSuccess) onBack()
                }
            }.onFailure { err ->
                isSaving = false
                saveErrorMessage = IdentityChangeRules.errorMessage(err.message)
                    ?: SupabaseSocialRepository.mapIdentitySaveError(err)
            }
        }
    }

    val derivedCountryName = countryNameForCode(selectedCountryCode) ?: ""
    val previewUser = remember(
        serverUser, name, handle, bio, gender, selectedAge, selectedCountryCode, derivedCountryName,
        isAgeSetOnServer, isCountrySetOnServer, ageChanged, countryChanged, photos.toList(), bannerUrl, audioPreviewTitle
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

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("edit_profile_studio_page"),
        color = echoScaffoldContainerColor()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Smoked Glass Studio Header
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG, MaterialTheme.colorScheme.surface),
                border = echoAdaptiveGlassBorder(AuroraGlassTint.CYAN),
                tonalElevation = if (ThemeManager.colors.isGlassyAtmospheric) 0.dp else 2.dp
            ) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                EchoHaptics.tick(view, EchoHapticManager.getInstance(context).isVibrationEnabled)
                                if (isPublicPreviewOn) isPublicPreviewOn = false else onBack()
                            },
                            modifier = Modifier.testTag("edit_studio_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to profile")
                        }
                        Text(
                            text = if (isPublicPreviewOn) "Public Preview" else "Edit Profile Studio",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val initialPhotosSnapshot = serverUser.photos.ifEmpty {
                            listOfNotNull(serverUser.avatarUrl.takeIf { it.isNotBlank() })
                        }
                        val hasPendingProfileEdits = name.trim() != serverUser.name.trim() ||
                            UsernameRules.normalize(handle) != UsernameRules.normalize(serverUser.handle) ||
                            bio.trim() != serverUser.bio.trim() ||
                            gender != serverUser.gender ||
                            ageChanged ||
                            countryChanged ||
                            bannerUrl != serverUser.bannerUrl ||
                            photos.toList() != initialPhotosSnapshot

                        TextButton(
                            onClick = {
                                EchoHaptics.tick(view, EchoHapticManager.getInstance(context).isVibrationEnabled)
                                if (hasPendingProfileEdits ||
                                    activeTab == EditStudioTab.IDENTITY_BIO ||
                                    activeTab == EditStudioTab.PHOTOS_GRID
                                ) {
                                    performSave(closeOnSuccess = true)
                                } else {
                                    onBack()
                                }
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("edit_studio_done_button")
                        ) {
                            Text("Done", fontWeight = FontWeight.Bold)
                        }
                    }

                    if (!isPublicPreviewOn) {
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(EditStudioTab.entries, key = { it.name }) { tab ->
                                val selected = activeTab == tab
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        echoAdaptiveSurfaceColor(AuroraGlassTint.BLUE, MaterialTheme.colorScheme.surfaceVariant)
                                    },
                                    border = if (selected) {
                                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
                                    } else {
                                        echoAdaptiveGlassBorder(AuroraGlassTint.BLUE, width = 0.7.dp)
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(50))
                                        .clickable {
                                            EchoHaptics.tick(view, EchoHapticManager.getInstance(context).isVibrationEnabled)
                                            activeTab = tab
                                        }
                                        .testTag(tab.tag)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = tab.title,
                                            fontSize = 12.5.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!postCountryChangeNotice.isNullOrBlank()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(postCountryChangeNotice.orEmpty(), fontSize = 12.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = onBack) { Text("Done", fontWeight = FontWeight.Bold) }
                    }
                }
            }

            if (!saveErrorMessage.isNullOrBlank()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
                ) {
                    Text(
                        text = saveErrorMessage.orEmpty(),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            if (isPublicPreviewOn) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.widthIn(max = 280.dp)
                    ) {
                        Text(
                            text = "How visitors see you in Discover:",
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
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Back to Studio")
                        }
                    }
                }
            } else {
                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    label = "EditStudioTabContent"
                ) { tab ->
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(top = 14.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        when (tab) {
                            EditStudioTab.IDENTITY_BIO -> item(key = "studio_identity") {
                                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    StudioIdentityAndBioSection(
                                        serverUser = serverUser,
                                        name = name,
                                        onNameChange = { name = it },
                                        handle = handle,
                                        onHandleChange = { handle = it },
                                        bio = bio,
                                        onBioChange = { bio = it },
                                        gender = gender,
                                        onGenderChange = { gender = it },
                                        selectedAge = selectedAge,
                                        ageChanged = ageChanged,
                                        isAgeSetOnServer = isAgeSetOnServer,
                                        canEditAge = canEditAge,
                                        ageHelperText = ageHelperText,
                                        selectedCountryCode = selectedCountryCode,
                                        countryChanged = countryChanged,
                                        isCountrySetOnServer = isCountrySetOnServer,
                                        canEditCountry = canEditCountry,
                                        countryHelperText = countryHelperText,
                                        isRefreshingServer = isRefreshingServer,
                                        onOpenAgeDialog = {
                                            if (isAgeSetOnServer) showAgeConfirmDialog = true else showAgePickerDialog = true
                                        },
                                        onOpenCountryDialog = {
                                            if (isCountrySetOnServer) showCountryConfirmDialog = true else showCountryPickerDialog = true
                                        }
                                    )
                                }
                            }

                            EditStudioTab.PHOTOS_GRID -> item(key = "studio_photos") {
                                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    StudioPhotosAndGridSection(
                                        photos = photos,
                                        bannerUrl = bannerUrl,
                                        isUploadingPhoto = isUploadingPhoto,
                                        uploadProgressText = uploadProgressText,
                                        onAddPhotosClick = {
                                            galleryPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        onAddBannerClick = {
                                            bannerPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        onClearBanner = { bannerUrl = "" },
                                        onEditPhotoAt = { editingPhotoIndex = it },
                                        onMakePrimary = { idx ->
                                            if (idx in 1 until photos.size) {
                                                val chosen = photos.removeAt(idx)
                                                photos.add(0, chosen)
                                            }
                                        },
                                        onMovePhoto = { from, to ->
                                            if (from in photos.indices && to in photos.indices && from != to) {
                                                val moved = photos.removeAt(from)
                                                photos.add(to, moved)
                                            }
                                        },
                                        onDeletePhoto = { idx ->
                                            if (photos.size > 1 && idx in photos.indices) {
                                                photos.removeAt(idx)
                                            } else {
                                                Toast.makeText(context, "Must keep at least 1 photo", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    )
                                }
                            }

                            EditStudioTab.QUESTIONS -> item(key = "studio_questions") {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = echoAdaptiveSurfaceColor(AuroraGlassTint.VIOLET, MaterialTheme.colorScheme.surfaceContainerHigh),
                                        border = echoAdaptiveGlassBorder(AuroraGlassTint.VIOLET),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Tap any prompt to answer or update who can see it. Answered prompts appear cleanly on your showcase profile.",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            lineHeight = 17.sp,
                                            modifier = Modifier.padding(14.dp)
                                        )
                                    }
                                    QuestionCardsSection(
                                        userId = currentUser.id,
                                        isOwnProfile = true
                                    )
                                }
                            }

                            EditStudioTab.VIBE_PRIVACY -> item(key = "studio_vibe") {
                                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    StudioVibeAndPrivacySection(
                                        audioPreviewTitle = audioPreviewTitle,
                                        onAudioPreviewSelect = { picked ->
                                            audioPreviewTitle = picked
                                            repository.setAuthoritativeCurrentUser(currentUser.copy(audioPreviewTitle = picked))
                                        },
                                        profileTracks = profileTracks,
                                        musicVisibility = musicVisibility,
                                        isEditingPlaylist = isEditingPlaylist,
                                        onToggleEditPlaylist = onToggleEditPlaylist,
                                        playingTrackId = playingTrackId,
                                        backgroundPlaybackEnabled = backgroundPlaybackEnabled,
                                        onRemoveTrack = onRemoveTrack,
                                        onMoveTrack = onMoveTrack,
                                        isPremium = isPremium,
                                        selectedAccentId = selectedAccentId,
                                        onSelectAccent = onSelectAccent,
                                        onSeePremium = onSeePremium,
                                        onOpenVisibilitySheet = onOpenVisibilitySheet,
                                        onOpenPublicPreview = { isPublicPreviewOn = true },
                                        showPersonaSwitcher = showPersonaSwitcher,
                                        users = users,
                                        currentUserId = currentUser.id,
                                        onSelectPersona = { repository.setCurrentUser(it) }
                                    )
                                }
                            }
                        }
                    }
                }

                if (activeTab == EditStudioTab.IDENTITY_BIO || activeTab == EditStudioTab.PHOTOS_GRID) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG, MaterialTheme.colorScheme.surface),
                        border = echoAdaptiveGlassBorder(AuroraGlassTint.CYAN),
                        tonalElevation = if (ThemeManager.colors.isGlassyAtmospheric) 0.dp else 4.dp
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            EPrimaryButton(
                                text = if (isSaving) "Saving..." else "Save Profile Changes",
                                enabled = !isSaving && !isRefreshingServer,
                                isLoading = isSaving,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("edit_studio_save_button"),
                                onClick = { performSave(closeOnSuccess = true) }
                            )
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
            text = { Text("You can change your age 1 time. After that it is locked. Every change is recorded.", fontSize = 14.sp) },
            confirmButton = {
                Button(
                    onClick = {
                        showAgeConfirmDialog = false
                        showAgePickerDialog = true
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAgeConfirmDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Cancel") }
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
            text = { Text("You can change your country 1 time. After that it is locked. Every change is recorded.", fontSize = 14.sp) },
            confirmButton = {
                Button(
                    onClick = {
                        showCountryConfirmDialog = false
                        showCountryPickerDialog = true
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showCountryConfirmDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Cancel") }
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
