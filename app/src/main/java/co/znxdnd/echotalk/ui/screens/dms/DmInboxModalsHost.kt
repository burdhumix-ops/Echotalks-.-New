package co.znxdnd.echotalk.ui.screens.dms

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.model.UserStoryGroup
import co.znxdnd.echotalk.data.repository.ChatBackgroundPreset
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.repository.StoriesRepository
import co.znxdnd.echotalk.ui.components.EchoConfirmationController
import co.znxdnd.echotalk.ui.components.StoryComposerSheet
import co.znxdnd.echotalk.ui.components.StoryViewerDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DmInboxModalsHost(
    repository: EchoTalkRepository,
    storiesRepository: StoriesRepository,
    currentUser: User,
    users: List<User>,
    blockedUsers: Set<String>,
    dms: Map<String, List<ChatMessage>>,
    chatBackground: ChatBackgroundPreset,
    showBackgroundDialog: Boolean,
    onDismissBackgroundDialog: () -> Unit,
    showStoryComposer: Boolean,
    onShowStoryComposerChange: (Boolean) -> Unit,
    activeStoryOwnerId: String?,
    onActiveStoryOwnerIdChange: (String?) -> Unit,
    storyGroups: List<UserStoryGroup>,
    selectedPartnerForActions: User?,
    onDismissPartnerActions: () -> Unit,
    partnerPendingDeletion: User?,
    onRequestDeletePartner: (User) -> Unit,
    onDismissDeletePartner: () -> Unit,
    activePartnerId: String?,
    dissolvingConversationIds: SnapshotStateList<String>,
    snackbarHostState: SnackbarHostState,
    confirmationController: EchoConfirmationController,
    onViewProfile: (User) -> Unit,
    onPinLimitReached: ((Int, Int) -> Unit)? = null,
    onAssignFolders: ((User) -> Unit)? = null
) {
    val archivedIds by repository.archivedPartnerIds.collectAsState()
    val pinnedIds by repository.pinnedPartnerIds.collectAsState()
    val mutedIds by repository.mutedPartnerIds.collectAsState()

    if (showBackgroundDialog) {
        ChatBackgroundDialog(
            current = chatBackground,
            onSelect = { preset ->
                repository.setChatBackground(preset)
                confirmationController.show("Wallpaper updated.")
                onDismissBackgroundDialog()
            },
            onDismiss = onDismissBackgroundDialog
        )
    }

    if (showStoryComposer) {
        StoryComposerSheet(
            storiesRepository = storiesRepository,
            currentUser = currentUser,
            knownUsers = users,
            onPosted = { _ ->
                onShowStoryComposerChange(false)
                confirmationController.show("Story shared.")
            },
            onDismiss = { onShowStoryComposerChange(false) }
        )
    }

    if (activeStoryOwnerId != null) {
        StoryViewerDialog(
            groups = storyGroups,
            initialOwnerId = activeStoryOwnerId,
            currentUser = currentUser,
            storiesRepository = storiesRepository,
            canReplyToOwner = { owner ->
                !blockedUsers.contains(owner.id) &&
                    owner.id != currentUser.id &&
                    repository.canReplyInStory(owner)
            },
            replyBlockedReason = { owner ->
                when {
                    blockedUsers.contains(owner.id) -> "You blocked this user."
                    else -> null
                }
            },
            onSendReply = { story, owner, replyText ->
                repository.sendDM(
                    recipientId = owner.id,
                    text = replyText,
                    replyToId = story.id,
                    replyToSender = owner.name,
                    replyToText = story.caption?.ifBlank { "Story reply" } ?: "Story reply"
                )
            },
            onAddOwnStory = {
                onActiveStoryOwnerIdChange(null)
                onShowStoryComposerChange(true)
            },
            onDismiss = { onActiveStoryOwnerIdChange(null) }
        )
    }

    if (selectedPartnerForActions != null) {
        val partner = selectedPartnerForActions
        val isPinned = pinnedIds.contains(partner.id)
        val isMuted = mutedIds.contains(partner.id)
        val isArchived = archivedIds.contains(partner.id)
        val isBlocked = blockedUsers.contains(partner.id)

        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismissPartnerActions,
            sheetState = sheetState,
            modifier = Modifier.testTag("dm_partner_actions_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 20.dp)
            ) {
                Text(
                    text = partner.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                SheetActionRow(
                    icon = Icons.Default.PushPin,
                    label = if (isPinned) "Unpin chat" else "Pin chat",
                    onClick = {
                        if (!isPinned && !repository.canPinMoreConversations(partner.id)) {
                            onDismissPartnerActions()
                            onPinLimitReached?.invoke(
                                repository.currentPinnedChatsLimit(),
                                repository.premiumPinnedChatsLimit()
                            )
                        } else {
                            val nowPinned = repository.togglePinConversation(partner.id)
                            confirmationController.show(if (nowPinned) "${partner.name} pinned." else "${partner.name} unpinned.")
                            onDismissPartnerActions()
                        }
                    }
                )
                SheetActionRow(
                    icon = if (isMuted) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                    label = if (isMuted) "Unmute notifications" else "Mute notifications",
                    onClick = {
                        val nowMuted = repository.toggleMuteConversation(partner.id)
                        confirmationController.show(if (nowMuted) "${partner.name} muted." else "${partner.name} unmuted.")
                        onDismissPartnerActions()
                    }
                )
                SheetActionRow(
                    icon = if (isArchived) Icons.Default.Unarchive else Icons.Default.Archive,
                    label = if (isArchived) "Unarchive chat" else "Archive chat",
                    onClick = {
                        if (isArchived) repository.unarchiveConversation(partner.id)
                        else repository.archiveConversation(partner.id)
                        confirmationController.show(
                            message = if (isArchived) "${partner.name} moved to All Chats." else "${partner.name} archived.",
                            actionLabel = "Undo",
                            onAction = {
                                if (isArchived) repository.archiveConversation(partner.id)
                                else repository.unarchiveConversation(partner.id)
                            }
                        )
                        onDismissPartnerActions()
                    }
                )
                SheetActionRow(
                    icon = Icons.Default.DoneAll,
                    label = "Mark as read",
                    onClick = {
                        val lastId = dms[partner.id]?.lastOrNull()?.id
                        repository.markDmConversationRead(partner.id, lastId)
                        confirmationController.show("Marked as read.")
                        onDismissPartnerActions()
                    }
                )
                if (onAssignFolders != null) {
                    SheetActionRow(
                        icon = Icons.Default.Folder,
                        label = "Folders",
                        onClick = {
                            onDismissPartnerActions()
                            onAssignFolders(partner)
                        }
                    )
                }
                SheetActionRow(
                    icon = Icons.Default.Person,
                    label = "View profile",
                    onClick = {
                        onDismissPartnerActions()
                        onViewProfile(partner)
                    }
                )
                SheetActionRow(
                    icon = Icons.Default.Block,
                    label = if (isBlocked) "Unblock ${partner.name}" else "Block ${partner.name}",
                    tint = MaterialTheme.colorScheme.error,
                    onClick = {
                        if (isBlocked) repository.unblockUser(partner.id) else repository.blockUser(partner.id)
                        confirmationController.show(
                            message = if (isBlocked) "${partner.name} unblocked." else "${partner.name} blocked.",
                            actionLabel = "Undo",
                            onAction = {
                                if (isBlocked) repository.blockUser(partner.id) else repository.unblockUser(partner.id)
                            }
                        )
                        onDismissPartnerActions()
                    }
                )
                SheetActionRow(
                    icon = Icons.Default.DeleteOutline,
                    label = "Delete chat",
                    tint = MaterialTheme.colorScheme.error,
                    onClick = {
                        onDismissPartnerActions()
                        onRequestDeletePartner(partner)
                    }
                )
            }
        }
    }

    if (partnerPendingDeletion != null) {
        val target = partnerPendingDeletion
        AlertDialog(
            onDismissRequest = onDismissDeletePartner,
            modifier = Modifier.testTag("dm_delete_confirm_dialog"),
            title = { Text("Delete conversation with ${target.name}?") },
            text = { Text("Messages in this thread will be cleared from your inbox. You can undo right after.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        if (!dissolvingConversationIds.contains(target.id)) {
                            dissolvingConversationIds.add(target.id)
                        }
                        if (activePartnerId == target.id) {
                            repository.setActivePartner(null)
                        }
                        onDismissDeletePartner()
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = onDismissDeletePartner,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

private fun EchoTalkRepository.canReplyInStory(owner: User): Boolean =
    owner.isFriend || owner.friendStatus == "accepted"

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint)
        Text(text = label, fontSize = 15.sp, color = tint, fontWeight = FontWeight.Medium)
    }
}
