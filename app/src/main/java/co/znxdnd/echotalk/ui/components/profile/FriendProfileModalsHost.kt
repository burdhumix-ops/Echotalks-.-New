package co.znxdnd.echotalk.ui.components.profile

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import co.znxdnd.echotalk.data.albums.ProfileAlbum
import co.znxdnd.echotalk.data.chat.ChatAppearanceConfig
import co.znxdnd.echotalk.data.chat.ChatAppearanceStore
import co.znxdnd.echotalk.data.experience.ExperienceFeaturesRepository
import co.znxdnd.echotalk.data.experience.QuietRoomSession
import co.znxdnd.echotalk.data.letters.LettersRepository
import co.znxdnd.echotalk.data.model.GameChallengeData
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import co.znxdnd.echotalk.data.remote.ChessOnlineRepository
import co.znxdnd.echotalk.data.remote.PendingChessNavigation
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.stories.SavedStoryRow
import co.znxdnd.echotalk.ui.components.ChessChallengeComposerDialog
import co.znxdnd.echotalk.ui.components.SafetyReportDialog
import co.znxdnd.echotalk.ui.components.VIRTUAL_GIFTS
import co.znxdnd.echotalk.ui.components.collections.AddToCollectionSheet
import co.znxdnd.echotalk.ui.components.media.MediaViewer
import co.znxdnd.echotalk.ui.components.media.MediaViewerItem
import co.znxdnd.echotalk.ui.components.showUndoWithCommit
import co.znxdnd.echotalk.ui.screens.albums.AlbumDetailScreen
import co.znxdnd.echotalk.ui.screens.dms.ChatBackgroundDialog
import co.znxdnd.echotalk.ui.screens.dms.DmChatThemeDialog
import co.znxdnd.echotalk.ui.screens.experience.MoodBoardScreen
import co.znxdnd.echotalk.ui.screens.experience.QuietRoomInviteSheet
import co.znxdnd.echotalk.ui.screens.experience.QuietRoomScreen
import co.znxdnd.echotalk.ui.screens.experience.SharedPlaylistScreen
import co.znxdnd.echotalk.ui.screens.experience.TimeCapsuleScreen
import co.znxdnd.echotalk.ui.screens.letters.LetterThreadScreen
import co.znxdnd.echotalk.ui.screens.profile.AvatarFullScreenViewer
import co.znxdnd.echotalk.ui.screens.profile.PrivateNoteSheet
import co.znxdnd.echotalk.ui.screens.profile.ProfileMuteSheet
import co.znxdnd.echotalk.ui.screens.profile.ProfileShareSheet
import co.znxdnd.echotalk.ui.screens.profile.saveFriendPrivateNote
import co.znxdnd.echotalk.ui.screens.profile.setChatMuteRpc
import co.znxdnd.echotalk.ui.screens.vault.VaultReasonCodes
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkPrimary
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkSecondary
import co.znxdnd.echotalk.ui.theme.auroraGlassBorder
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import co.znxdnd.echotalk.utils.EchoHapticManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
fun FriendProfileModalsHost(
    user: User,
    liveUser: User,
    viewerUserId: String,
    photoList: List<String>,
    isAuroraPulse: Boolean,
    isPartnerBlocked: Boolean,
    isSendingChessChallenge: Boolean,
    onSetSendingChessChallenge: (Boolean) -> Unit,
    showAvatarViewer: Boolean,
    onDismissAvatarViewer: () -> Unit,
    showShareSheet: Boolean,
    onDismissShareSheet: () -> Unit,
    showPrivateNoteSheet: Boolean,
    privateNoteDraft: String,
    onSavePrivateNoteDraft: (String) -> Unit,
    onDismissPrivateNoteSheet: () -> Unit,
    showMuteSheet: Boolean,
    onDismissMuteSheet: () -> Unit,
    showGiftSheet: Boolean,
    onDismissGiftSheet: () -> Unit,
    showChessChallengeDialog: Boolean,
    onDismissChessChallengeDialog: () -> Unit,
    showReportProfileDialog: Boolean,
    onOpenReportProfileDialog: () -> Unit,
    onDismissReportProfileDialog: () -> Unit,
    showLetterThread: Boolean,
    onDismissLetterThread: () -> Unit,
    showBlockProfileDialog: Boolean,
    onDismissBlockProfileDialog: () -> Unit,
    selectedSavedStory: SavedStoryRow?,
    onDismissSavedStory: () -> Unit,
    showCollectionSheet: Boolean,
    onDismissCollectionSheet: () -> Unit,
    selectedAlbum: ProfileAlbum?,
    onDismissAlbum: () -> Unit,
    viewerStartIndex: Int?,
    onDismissMediaViewer: () -> Unit,
    showMoodBoard: Boolean,
    onDismissMoodBoard: () -> Unit,
    showSharedPlaylist: Boolean,
    onOpenSharedPlaylist: () -> Unit,
    onDismissSharedPlaylist: () -> Unit,
    showQuietInviteSheet: Boolean,
    onDismissQuietInviteSheet: () -> Unit,
    activeQuietSession: QuietRoomSession?,
    onSetActiveQuietSession: (QuietRoomSession?) -> Unit,
    showTimeCapsule: Boolean,
    onDismissTimeCapsule: () -> Unit,
    repository: EchoTalkRepository,
    viewerRepo: EchoTalkRepository,
    expFeaturesRepo: ExperienceFeaturesRepository,
    snackbarHostState: SnackbarHostState,
    profileScope: CoroutineScope,
    onDismissProfile: () -> Unit,
    onLaunchGameChallenge: ((String, String) -> Unit)?,
    onOpenSafetyCenter: (() -> Unit)?,
    showChatThemeDialog: Boolean = false,
    onDismissChatThemeDialog: () -> Unit = {}
) {
    val context = LocalContext.current
    val view = LocalView.current

    if (showAvatarViewer) {
        AvatarFullScreenViewer(
            avatarUrl = liveUser.avatarUrl,
            displayName = liveUser.name,
            onDismiss = onDismissAvatarViewer
        )
    }

    if (showShareSheet) {
        ProfileShareSheet(
            username = liveUser.handle,
            displayName = liveUser.name,
            onDismiss = onDismissShareSheet
        )
    }

    if (showPrivateNoteSheet) {
        PrivateNoteSheet(
            initialNote = privateNoteDraft,
            onSave = { savedNote ->
                onSavePrivateNoteDraft(savedNote)
                profileScope.launch {
                    saveFriendPrivateNote(viewerUserId, liveUser.id, savedNote)
                        .onSuccess {
                            Toast.makeText(context, "Private note saved.", Toast.LENGTH_SHORT).show()
                        }
                        .onFailure { err ->
                            Toast.makeText(context, err.message ?: "Could not save note.", Toast.LENGTH_SHORT).show()
                        }
                }
            },
            onDismiss = onDismissPrivateNoteSheet
        )
    }

    if (showMuteSheet) {
        ProfileMuteSheet(
            onSelectOption = { option ->
                profileScope.launch {
                    setChatMuteRpc(liveUser.id, option)
                        .onSuccess {
                            Toast.makeText(context, "Notifications: ${option.label}", Toast.LENGTH_SHORT).show()
                        }
                        .onFailure { err ->
                            Toast.makeText(context, err.message ?: "Could not update mute setting.", Toast.LENGTH_SHORT).show()
                        }
                }
            },
            onDismiss = onDismissMuteSheet
        )
    }

    if (showGiftSheet) {
        AlertDialog(
            onDismissRequest = onDismissGiftSheet,
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = onDismissGiftSheet) {
                    Text("Cancel", color = if (isAuroraPulse) AuroraPulseInkSecondary else Color.White.copy(alpha = 0.7f))
                }
            },
            containerColor = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG, Color(0xFF131B2B)),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(text = "\uD83C\uDF81", fontSize = 22.sp)
                    Text(
                        "Send a Gift to ${user.name}",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Gifts give instant spark boosts and send celebratory animations in DMs!",
                        fontSize = 11.sp,
                        color = if (isAuroraPulse) AuroraPulseInkSecondary else Color.White.copy(alpha = 0.7f)
                    )
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(VIRTUAL_GIFTS, key = { it.name }) { gift ->
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        EchoHapticManager.getInstance(context).performPixelConfirm(view)
                                        repository.sendVirtualGift(user.id, gift.name, gift.emoji)
                                        Toast.makeText(context, "Sent ${gift.emoji} ${gift.name} to ${user.name}!", Toast.LENGTH_SHORT).show()
                                        onDismissGiftSheet()
                                    },
                                shape = RoundedCornerShape(14.dp),
                                color = echoAdaptiveSurfaceColor(AuroraGlassTint.PINK, Color(0x1AFFFFFF)),
                                border = if (isAuroraPulse) auroraGlassBorder(1f, AuroraGlassTint.PINK) else null
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(text = gift.emoji, fontSize = 28.sp)
                                    Text(
                                        text = gift.name,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White
                                    )
                                    Text(
                                        text = gift.cost,
                                        fontSize = 9.sp,
                                        color = if (isAuroraPulse) Color(0xFFB45309) else Color(0xFFFBBF24)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        )
    }

    if (showChessChallengeDialog) {
        var challengeErr by remember { mutableStateOf<String?>(null) }
        ChessChallengeComposerDialog(
            targetTitle = "Challenge ${user.name}",
            subtitle = "Send a timed 1v1 Chess match invite",
            isSubmitting = isSendingChessChallenge,
            errorText = challengeErr,
            onDismiss = onDismissChessChallengeDialog,
            onConfirm = { preset, colorPref ->
                onSetSendingChessChallenge(true)
                challengeErr = null
                profileScope.launch {
                    val onlineRepo = ChessOnlineRepository.getInstance()
                    val created = onlineRepo.createChallenge(
                        kind = "friend",
                        toUserId = user.id,
                        baseSeconds = preset.baseSeconds,
                        incSeconds = preset.incrementSeconds,
                        colorPref = colorPref
                    )
                    val ch = created.getOrNull()
                    val expiresAtMs = ch?.expiresAt?.let { onlineRepo.parseIsoMs(it) }
                        ?: (System.currentTimeMillis() + 5 * 60_000L)
                    repository.sendDM(
                        recipientId = user.id,
                        text = "♟️ Challenged you to ${preset.label} Chess!",
                        challengeData = GameChallengeData(
                            gameId = ch?.gameId ?: "chess",
                            gameTitle = "Grandmaster Chess",
                            challenger = repository.currentUser.value.name,
                            opponent = user.name,
                            status = "pending",
                            challengeId = ch?.id ?: "",
                            challengeCode = ch?.code ?: "",
                            timeControlLabel = preset.label,
                            preferredColor = colorPref,
                            expiresAtMs = expiresAtMs,
                            kind = "friend"
                        )
                    )
                    onSetSendingChessChallenge(false)
                    onDismissChessChallengeDialog()
                    ch?.let {
                        onlineRepo.setPendingNavigation(
                            PendingChessNavigation(
                                challengeId = it.id,
                                challengeCode = it.code,
                                gameId = it.gameId,
                                opponentName = user.name
                            )
                        )
                    }
                    onDismissProfile()
                    onLaunchGameChallenge?.invoke("chess", user.name)
                }
            }
        )
    }

    if (showReportProfileDialog) {
        var isSubmittingReport by remember { mutableStateOf(false) }
        var reportError by remember { mutableStateOf<String?>(null) }

        SafetyReportDialog(
            title = "Report ${user.name}",
            subtitle = "Select a safety reason to send this profile to our review team:",
            isSubmitting = isSubmittingReport,
            errorMessage = reportError,
            submitButtonTestTag = "profile_report_submit_button",
            onDismiss = onDismissReportProfileDialog,
            onSubmit = { selectedReasonCode, reportNote ->
                isSubmittingReport = true
                reportError = null
                profileScope.launch {
                    val result = viewerRepo.submitSafetyVaultReport(
                        subjectUserId = user.id,
                        reasonCode = selectedReasonCode,
                        itemKind = "text",
                        itemRef = "profile:${user.id}",
                        itemText = reportNote.ifBlank { "Profile report on @${user.handle.removePrefix("@")}" },
                        contextKind = "profile"
                    )
                    isSubmittingReport = false
                    result.onSuccess {
                        onDismissReportProfileDialog()
                        profileScope.launch {
                            if (onOpenSafetyCenter != null) {
                                val actionResult = snackbarHostState.showSnackbar(
                                    message = VaultReasonCodes.REPORT_CONFIRMATION_MESSAGE,
                                    actionLabel = "See your reports",
                                    duration = SnackbarDuration.Long
                                )
                                if (actionResult == SnackbarResult.ActionPerformed) {
                                    onDismissProfile()
                                    onOpenSafetyCenter()
                                }
                            } else {
                                snackbarHostState.showSnackbar(
                                    message = VaultReasonCodes.REPORT_CONFIRMATION_MESSAGE,
                                    duration = SnackbarDuration.Short
                                )
                            }
                        }
                    }.onFailure { err ->
                        reportError = err.message ?: "Could not submit report."
                    }
                }
            }
        )
    }

    if (showLetterThread) {
        BackHandler { onDismissLetterThread() }
        LetterThreadScreen(
            partnerId = user.id,
            partnerName = user.name,
            currentUserId = viewerUserId,
            repository = remember { LettersRepository.getInstance() },
            onBack = onDismissLetterThread,
            modifier = Modifier.fillMaxSize()
        )
    }

    if (showBlockProfileDialog) {
        AlertDialog(
            onDismissRequest = onDismissBlockProfileDialog,
            title = {
                Text(
                    text = if (isPartnerBlocked) "Unblock ${user.name}?" else "Block ${user.name}?",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Text(
                    text = if (isPartnerBlocked) {
                        "They will be able to message and call you again."
                    } else {
                        "They won't be able to send you messages or calls."
                    },
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (isPartnerBlocked) {
                            viewerRepo.unblockUser(user.id)
                            profileScope.launch {
                                showUndoWithCommit(
                                    hostState = snackbarHostState,
                                    message = "${user.name} unblocked",
                                    onRestore = { viewerRepo.blockUser(user.id) },
                                    onCommit = {}
                                )
                            }
                        } else {
                            viewerRepo.blockUser(user.id)
                            Toast.makeText(context, "${user.name} blocked.", Toast.LENGTH_SHORT).show()
                        }
                        onDismissBlockProfileDialog()
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("profile_block_confirm_button")
                ) {
                    Text(if (isPartnerBlocked) "Unblock" else "Block")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = onDismissBlockProfileDialog,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    selectedSavedStory?.let { storyRow ->
        SavedStoryViewer(
            row = storyRow,
            isCurrentUser = (user.id == viewerUserId),
            onDismiss = onDismissSavedStory
        )
    }

    if (showCollectionSheet) {
        AddToCollectionSheet(
            kind = "profile",
            refId = user.id,
            itemTitle = user.name,
            onDismiss = onDismissCollectionSheet
        )
    }

    selectedAlbum?.let { album ->
        Dialog(
            onDismissRequest = onDismissAlbum,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            AlbumDetailScreen(
                album = album,
                ownerUserId = user.id,
                isOwnAlbum = (user.id == viewerUserId),
                onBack = onDismissAlbum
            )
        }
    }

    viewerStartIndex?.let { startIdx ->
        val viewerItems = remember(photoList, user.id, user.name) {
            photoList.filter { it.isNotBlank() }.mapIndexed { idx, url ->
                MediaViewerItem(
                    id = "profile_photo_${user.id}_$idx",
                    imageUrl = url,
                    caption = user.name,
                    collectionKind = "profile",
                    collectionRefId = user.id
                )
            }
        }
        if (viewerItems.isNotEmpty()) {
            MediaViewer(
                items = viewerItems,
                initialIndex = startIdx.coerceIn(0, viewerItems.lastIndex),
                onDismiss = onDismissMediaViewer,
                onReport = if (user.id != viewerUserId) {
                    {
                        onDismissMediaViewer()
                        onOpenReportProfileDialog()
                    }
                } else null
            )
        }
    }

    if (showMoodBoard) {
        Dialog(
            onDismissRequest = onDismissMoodBoard,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            MoodBoardScreen(
                friendId = user.id,
                friendName = user.name,
                currentUserId = viewerUserId,
                onBack = onDismissMoodBoard
            )
        }
    }

    if (showSharedPlaylist) {
        Dialog(
            onDismissRequest = onDismissSharedPlaylist,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            SharedPlaylistScreen(
                friendId = user.id,
                friendName = user.name,
                onBack = onDismissSharedPlaylist
            )
        }
    }

    if (showQuietInviteSheet) {
        QuietRoomInviteSheet(
            friendName = user.name,
            onSelectMinutes = { minutes ->
                onDismissQuietInviteSheet()
                profileScope.launch {
                    expFeaturesRepo.inviteQuietRoom(user.id, minutes)
                        .onSuccess { sessionId ->
                            onSetActiveQuietSession(
                                QuietRoomSession(
                                    id = sessionId,
                                    status = "invited",
                                    minutes = minutes,
                                    iAmHost = true,
                                    otherName = user.name
                                )
                            )
                        }
                        .onFailure { err ->
                            snackbarHostState.showSnackbar(err.message ?: "Could not start a quiet room.")
                        }
                }
            },
            onDismiss = onDismissQuietInviteSheet
        )
    }

    activeQuietSession?.let { session ->
        Dialog(
            onDismissRequest = { onSetActiveQuietSession(null) },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            QuietRoomScreen(
                session = session,
                onClose = { onSetActiveQuietSession(null) },
                onPlayPlaylist = {
                    onSetActiveQuietSession(null)
                    onOpenSharedPlaylist()
                }
            )
        }
    }

    if (showTimeCapsule) {
        Dialog(
            onDismissRequest = onDismissTimeCapsule,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            TimeCapsuleScreen(
                friends = listOf(liveUser),
                onBack = onDismissTimeCapsule
            )
        }
    }

    var showWallpaperDialog by remember { mutableStateOf(false) }
    if (showChatThemeDialog) {
        val chatBackground by repository.chatBackground.collectAsState()
        val appearanceStore = remember(context) { ChatAppearanceStore.getInstance(context) }
        val chatAppearance by appearanceStore.configFlow.collectAsState(initial = ChatAppearanceConfig())
        val personalizationManager = remember(context) { PersonalizationManager.getInstance(context) }
        DmChatThemeDialog(
            chatBackground = chatBackground,
            chatAppearance = chatAppearance,
            personalizationManager = personalizationManager,
            onOpenWallpaperPicker = { showWallpaperDialog = true },
            onThemeUpdated = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() },
            onDismiss = onDismissChatThemeDialog
        )
    }

    if (showWallpaperDialog) {
        val chatBackground by repository.chatBackground.collectAsState()
        ChatBackgroundDialog(
            current = chatBackground,
            onSelect = { preset ->
                repository.setChatBackground(preset)
                Toast.makeText(context, "Wallpaper updated.", Toast.LENGTH_SHORT).show()
                showWallpaperDialog = false
            },
            onDismiss = { showWallpaperDialog = false }
        )
    }
}
