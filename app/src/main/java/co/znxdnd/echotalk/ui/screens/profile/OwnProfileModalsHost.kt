package co.znxdnd.echotalk.ui.screens.profile

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import co.znxdnd.echotalk.companion.controller.LivingCompanionController
import co.znxdnd.echotalk.companion.ui.CompanionStudioDialog
import co.znxdnd.echotalk.data.albums.ProfileAlbum
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.presence.PresenceState
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.stories.SavedStoryRow
import co.znxdnd.echotalk.ui.components.EditProfileDialog
import co.znxdnd.echotalk.ui.components.defaultFindPeopleRpc
import co.znxdnd.echotalk.ui.components.media.MediaViewer
import co.znxdnd.echotalk.ui.components.media.MediaViewerItem
import co.znxdnd.echotalk.ui.components.presence.PresencePickerSheet
import co.znxdnd.echotalk.ui.components.profile.SavedStoryViewer
import co.znxdnd.echotalk.ui.screens.albums.AlbumDetailScreen
import co.znxdnd.echotalk.ui.screens.experience.TimeCapsuleScreen
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.auroraGlassBorder
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import kotlinx.coroutines.launch

@Composable
fun AddSavedMomentNoteDialog(
    onDismiss: () -> Unit,
    onSaveNote: (title: String, body: String) -> Unit
) {
    var noteDraftTitle by remember { mutableStateOf("") }
    var noteDraftBody by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.imePadding(),
            shape = RoundedCornerShape(22.dp),
            color = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG),
            border = if (ThemeManager.colors.isAuroraPulse) auroraGlassBorder(1f, AuroraGlassTint.DIALOG) else null
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Save a Personal Note",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = noteDraftTitle,
                    onValueChange = { if (it.length <= 50) noteDraftTitle = it },
                    label = { Text("Title (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = noteDraftBody,
                    onValueChange = { if (it.length <= 220) noteDraftBody = it },
                    label = { Text("Moment or thought") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Button(
                        enabled = noteDraftBody.isNotBlank(),
                        onClick = { onSaveNote(noteDraftTitle, noteDraftBody) }
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }
}

@Composable
fun OwnProfileModalsHost(
    currentUser: User,
    users: List<User>,
    repository: EchoTalkRepository,
    companionController: LivingCompanionController,
    myPresence: PresenceState,
    tabSettings: ProfileTabSettings,
    selectedSavedStory: SavedStoryRow?,
    onDismissSavedStory: () -> Unit,
    showEditProfileDialog: Boolean,
    onDismissEditProfileDialog: () -> Unit,
    showCompanionStudio: Boolean,
    onDismissCompanionStudio: () -> Unit,
    showPresencePicker: Boolean,
    onDismissPresencePicker: () -> Unit,
    selectedAlbum: ProfileAlbum?,
    onDismissAlbum: () -> Unit,
    onAlbumChanged: () -> Unit,
    mediaViewerItems: List<MediaViewerItem>?,
    onDismissMediaViewer: () -> Unit,
    showTimeCapsulesScreen: Boolean,
    onDismissTimeCapsulesScreen: () -> Unit,
    showAvatarViewer: Boolean,
    onDismissAvatarViewer: () -> Unit,
    showShareSheet: Boolean,
    onDismissShareSheet: () -> Unit,
    onOpenSavedMessages: () -> Unit,
    showVisibilitySheet: Boolean,
    onSaveTabSettings: (ProfileTabSettings) -> Unit,
    onDismissVisibilitySheet: () -> Unit,
    showQrScanner: Boolean,
    onViewScannedProfile: (User) -> Unit,
    onDismissQrScanner: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    selectedSavedStory?.let { storyRow ->
        SavedStoryViewer(
            row = storyRow,
            isCurrentUser = true,
            onDismiss = onDismissSavedStory
        )
    }

    if (showEditProfileDialog) {
        EditProfileDialog(
            currentUser = currentUser,
            repository = repository,
            onDismiss = onDismissEditProfileDialog
        )
    }

    if (showCompanionStudio) {
        CompanionStudioDialog(
            controller = companionController,
            onDismiss = onDismissCompanionStudio
        )
    }

    if (showPresencePicker) {
        PresencePickerSheet(
            initialState = myPresence,
            onDismiss = onDismissPresencePicker
        )
    }

    selectedAlbum?.let { album ->
        Dialog(
            onDismissRequest = onDismissAlbum,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            AlbumDetailScreen(
                album = album,
                ownerUserId = currentUser.id,
                isOwnAlbum = true,
                onBack = onDismissAlbum,
                onChanged = onAlbumChanged
            )
        }
    }

    mediaViewerItems?.let { viewerList ->
        MediaViewer(
            items = viewerList,
            initialIndex = 0,
            onDismiss = onDismissMediaViewer
        )
    }

    if (showTimeCapsulesScreen) {
        val friendsList = remember(users, currentUser.id) {
            users.filter { it.id != currentUser.id && (it.isFriend || it.friendStatus == "accepted") }
        }
        Dialog(
            onDismissRequest = onDismissTimeCapsulesScreen,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            TimeCapsuleScreen(
                friends = friendsList,
                onBack = onDismissTimeCapsulesScreen
            )
        }
    }

    if (showAvatarViewer) {
        AvatarFullScreenViewer(
            avatarUrl = currentUser.avatarUrl,
            displayName = currentUser.name,
            onDismiss = onDismissAvatarViewer
        )
    }

    if (showShareSheet) {
        ProfileShareSheet(
            username = currentUser.handle,
            displayName = currentUser.name,
            onDismiss = onDismissShareSheet,
            onOpenSavedMessages = onOpenSavedMessages
        )
    }

    if (showVisibilitySheet) {
        ProfileVisibilitySheet(
            initialSettings = tabSettings,
            onSaved = { saved ->
                onSaveTabSettings(saved)
                Toast.makeText(context, "Profile tab settings saved.", Toast.LENGTH_SHORT).show()
            },
            onDismiss = onDismissVisibilitySheet
        )
    }

    if (showQrScanner) {
        QrScanSheet(
            onProfileScanned = { scannedUsername ->
                scope.launch {
                    val found = users.firstOrNull {
                        it.handle.removePrefix("@").equals(scannedUsername, ignoreCase = true)
                    } ?: defaultFindPeopleRpc(scannedUsername, 5).getOrDefault(emptyList())
                        .firstOrNull { (it.username ?: "").equals(scannedUsername, ignoreCase = true) }
                        ?.let { person ->
                            User(
                                id = person.id,
                                name = person.displayName,
                                handle = "@${person.username ?: scannedUsername}",
                                avatarUrl = person.avatarUrl,
                                isVerified = person.isVerified
                            )
                        }
                    if (found != null) {
                        onViewScannedProfile(found)
                    } else {
                        Toast.makeText(context, "No profile found for @$scannedUsername", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDismiss = onDismissQrScanner
        )
    }
}
