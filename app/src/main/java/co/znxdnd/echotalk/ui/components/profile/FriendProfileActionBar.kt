package co.znxdnd.echotalk.ui.components.profile

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.calling.CallController
import co.znxdnd.echotalk.calling.CallType
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.components.FriendRequestConfirmDialog
import co.znxdnd.echotalk.ui.components.design.EPrimaryButton
import co.znxdnd.echotalk.ui.screens.profile.ProfileContactCardHelper
import co.znxdnd.echotalk.ui.screens.profile.ProfileLinkHelper
import co.znxdnd.echotalk.ui.theme.EchoTypeScale
import co.znxdnd.echotalk.utils.EchoHapticManager
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FriendProfileActionBar(
    user: User,
    liveUser: User,
    viewerUserId: String,
    askBeforeFriendRequest: Boolean,
    isInFlight: Boolean,
    isPending: Boolean,
    isAccepted: Boolean,
    isDeclined: Boolean,
    requesterId: String?,
    isPartnerBlocked: Boolean,
    pinnedPartnerIds: Set<String>,
    archivedPartnerIds: Set<String>,
    showMoreActionsMenu: Boolean,
    onSetShowMoreActionsMenu: (Boolean) -> Unit,
    repository: EchoTalkRepository,
    onStartDM: (User) -> Unit,
    onDismiss: () -> Unit,
    onOpenGiftSheet: () -> Unit,
    onOpenLetterThread: () -> Unit,
    onOpenPrivateNote: () -> Unit,
    onOpenShareSheet: () -> Unit,
    onOpenQuietInvite: () -> Unit,
    onOpenTimeCapsule: () -> Unit,
    onOpenMuteSheet: () -> Unit,
    onOpenReportDialog: () -> Unit,
    onOpenBlockDialog: () -> Unit,
    onOpenChatTheme: () -> Unit = {}
) {
    val context = LocalContext.current
    val view = LocalView.current
    val dialogScope = rememberCoroutineScope()
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    var showFriendRequestConfirm by remember { mutableStateOf(false) }
    val isOutgoingPending = isPending && (requesterId == null || requesterId == viewerUserId)

    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("profile_action_bar_row"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        EPrimaryButton(
            text = "Message",
            onClick = {
                EchoHapticManager.getInstance(context).performPixelClick(view)
                onDismiss()
                onStartDM(user)
            },
            modifier = Modifier.testTag("profile_message_button"),
            leadingIcon = Icons.AutoMirrored.Filled.Send
        )

        Surface(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(20.dp))
                .clickable(enabled = !isInFlight && !isAccepted) {
                    EchoHapticManager.getInstance(context).performPixelConfirm(view)
                    if (isOutgoingPending) {
                        dialogScope.launch {
                            repository.cancelFriendRequestSuspend(liveUser.id)
                                .onFailure { err ->
                                    Toast.makeText(
                                        context,
                                        err.message ?: "Could not cancel request.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                        }
                    } else if (askBeforeFriendRequest) {
                        showFriendRequestConfirm = true
                    } else {
                        dialogScope.launch {
                            repository.sendFriendRequestSuspend(liveUser.id, confirmedByUser = true)
                                .onFailure { err ->
                                    Toast.makeText(
                                        context,
                                        err.message ?: "Could not send request.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                        }
                    }
                }
                .testTag("profile_friend_action_button"),
            shape = RoundedCornerShape(20.dp),
            color = when {
                isAccepted -> MaterialTheme.colorScheme.primaryContainer
                isPending -> MaterialTheme.colorScheme.tertiaryContainer
                isDeclined -> MaterialTheme.colorScheme.errorContainer
                else -> MaterialTheme.colorScheme.surfaceContainerHigh
            }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = when {
                        isInFlight -> "Sending..."
                        isAccepted -> "✓ Friends"
                        isOutgoingPending -> "Cancel request"
                        isPending -> "Accept"
                        isDeclined -> "Declined"
                        else -> "Request"
                    },
                    fontSize = EchoTypeScale.minFontSize,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        isAccepted -> MaterialTheme.colorScheme.onPrimaryContainer
                        isPending -> MaterialTheme.colorScheme.onTertiaryContainer
                        isDeclined -> MaterialTheme.colorScheme.onErrorContainer
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Box {
            IconButton(
                onClick = {
                    EchoHapticManager.getInstance(context).performPixelClick(view)
                    onSetShowMoreActionsMenu(true)
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .testTag("profile_more_actions_button")
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "More actions",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            DropdownMenu(
                expanded = showMoreActionsMenu,
                onDismissRequest = { onSetShowMoreActionsMenu(false) }
            ) {
                DropdownMenuItem(
                    text = { Text("Voice Call") },
                    leadingIcon = { Icon(Icons.Default.Call, contentDescription = null) },
                    onClick = {
                        onSetShowMoreActionsMenu(false)
                        EchoHapticManager.getInstance(context).performPixelClick(view)
                        onDismiss()
                        CallController.getInstance().startOutgoingCall(user, CallType.AUDIO)
                    },
                    modifier = Modifier.testTag("profile_voice_call_menu_item")
                )
                DropdownMenuItem(
                    text = { Text("Video Call") },
                    leadingIcon = { Icon(Icons.Default.Videocam, contentDescription = null) },
                    onClick = {
                        onSetShowMoreActionsMenu(false)
                        EchoHapticManager.getInstance(context).performPixelClick(view)
                        onDismiss()
                        CallController.getInstance().startOutgoingCall(user, CallType.VIDEO)
                    },
                    modifier = Modifier.testTag("profile_video_call_menu_item")
                )
                DropdownMenuItem(
                    text = { Text("Gift") },
                    leadingIcon = { Icon(Icons.Default.CardGiftcard, contentDescription = null) },
                    onClick = {
                        onSetShowMoreActionsMenu(false)
                        EchoHapticManager.getInstance(context).performPixelClick(view)
                        onOpenGiftSheet()
                    },
                    modifier = Modifier.testTag("profile_gift_button")
                )
                if (isAccepted && user.id != viewerUserId) {
                    DropdownMenuItem(
                        text = { Text("Write a letter") },
                        leadingIcon = { Icon(Icons.Default.MailOutline, contentDescription = null) },
                        onClick = {
                            onSetShowMoreActionsMenu(false)
                            onOpenLetterThread()
                        },
                        modifier = Modifier.testTag("profile_write_letter_button")
                    )
                    DropdownMenuItem(
                        text = { Text("Private note") },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                        onClick = {
                            onSetShowMoreActionsMenu(false)
                            onOpenPrivateNote()
                        },
                        modifier = Modifier.testTag("profile_private_note_menu_item")
                    )
                }
                DropdownMenuItem(
                    text = { Text("Share") },
                    leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                    onClick = {
                        onSetShowMoreActionsMenu(false)
                        onOpenShareSheet()
                    },
                    modifier = Modifier.testTag("profile_share_menu_item")
                )
                DropdownMenuItem(
                    text = { Text("Copy link") },
                    leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                    onClick = {
                        onSetShowMoreActionsMenu(false)
                        val link = ProfileLinkHelper.buildProfileLink(liveUser.handle)
                        clipboardManager.setText(AnnotatedString(link))
                        Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.testTag("profile_copy_link_menu_item")
                )
                DropdownMenuItem(
                    text = { Text("Send contact card") },
                    leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
                    onClick = {
                        onSetShowMoreActionsMenu(false)
                        val cardText = ProfileContactCardHelper
                            .buildContactCardText(liveUser.name, liveUser.handle, liveUser.bio)
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, cardText)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Send contact card"))
                    },
                    modifier = Modifier.testTag("profile_contact_card_menu_item")
                )
                if (isAccepted && user.id != viewerUserId) {
                    DropdownMenuItem(
                        text = { Text("Invite to a quiet room") },
                        leadingIcon = { Icon(Icons.Default.SelfImprovement, contentDescription = null) },
                        onClick = {
                            onSetShowMoreActionsMenu(false)
                            onOpenQuietInvite()
                        },
                        modifier = Modifier.testTag("profile_quiet_room_menu_item")
                    )
                    DropdownMenuItem(
                        text = { Text("Send a time capsule") },
                        leadingIcon = { Icon(Icons.Default.HourglassTop, contentDescription = null) },
                        onClick = {
                            onSetShowMoreActionsMenu(false)
                            onOpenTimeCapsule()
                        },
                        modifier = Modifier.testTag("profile_time_capsule_menu_item")
                    )
                    val isPinned = pinnedPartnerIds.contains(liveUser.id)
                    DropdownMenuItem(
                        text = { Text(if (isPinned) "Unpin chat" else "Pin chat") },
                        leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null) },
                        onClick = {
                            onSetShowMoreActionsMenu(false)
                            val ok = repository.togglePinConversation(liveUser.id)
                            val msg = when {
                                !isPinned && !ok -> "Pin limit reached."
                                isPinned -> "Chat unpinned"
                                else -> "Chat pinned"
                            }
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.testTag("profile_pin_chat_menu_item")
                    )
                    val isArchived = archivedPartnerIds.contains(liveUser.id)
                    DropdownMenuItem(
                        text = { Text(if (isArchived) "Unarchive chat" else "Archive chat") },
                        leadingIcon = { Icon(Icons.Default.Archive, contentDescription = null) },
                        onClick = {
                            onSetShowMoreActionsMenu(false)
                            if (isArchived) {
                                repository.unarchiveConversation(liveUser.id)
                                Toast.makeText(context, "Chat unarchived", Toast.LENGTH_SHORT).show()
                            } else {
                                repository.archiveConversation(liveUser.id)
                                Toast.makeText(context, "Chat archived", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.testTag("profile_archive_chat_menu_item")
                    )
                }
                if (user.id != viewerUserId) {
                    DropdownMenuItem(
                        text = { Text("Chat theme") },
                        leadingIcon = { Icon(Icons.Default.Palette, contentDescription = null) },
                        onClick = {
                            onSetShowMoreActionsMenu(false)
                            onOpenChatTheme()
                        },
                        modifier = Modifier.testTag("profile_chat_theme_menu_item")
                    )
                    DropdownMenuItem(
                        text = { Text("Mute") },
                        leadingIcon = { Icon(Icons.Default.NotificationsOff, contentDescription = null) },
                        onClick = {
                            onSetShowMoreActionsMenu(false)
                            onOpenMuteSheet()
                        },
                        modifier = Modifier.testTag("profile_mute_menu_item")
                    )
                    DropdownMenuItem(
                        text = { Text("Report") },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Flag,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            onSetShowMoreActionsMenu(false)
                            onOpenReportDialog()
                        },
                        modifier = Modifier.testTag("profile_report_button")
                    )
                    DropdownMenuItem(
                        text = { Text(if (isPartnerBlocked) "Unblock" else "Block") },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Block,
                                contentDescription = null,
                                tint = if (isPartnerBlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        },
                        onClick = {
                            onSetShowMoreActionsMenu(false)
                            onOpenBlockDialog()
                        },
                        modifier = Modifier.testTag("profile_block_button")
                    )
                }
            }
        }

        if (showFriendRequestConfirm) {
            val isIncoming = isPending && !requesterId.isNullOrBlank() && requesterId != viewerUserId
            FriendRequestConfirmDialog(
                targetName = liveUser.name,
                isIncomingPending = isIncoming,
                onDismiss = { showFriendRequestConfirm = false },
                onConfirm = {
                    showFriendRequestConfirm = false
                    dialogScope.launch {
                        repository.sendFriendRequestSuspend(liveUser.id, confirmedByUser = true)
                            .onFailure { err ->
                                Toast.makeText(
                                    context,
                                    err.message ?: "Could not send request.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                    }
                }
            )
        }
    }
}
