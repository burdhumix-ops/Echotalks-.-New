package co.znxdnd.echotalk.ui.screens.dms

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.ui.components.TelegramDustDisintegrator
import co.znxdnd.echotalk.ui.components.countryFlagForCode
import co.znxdnd.echotalk.ui.components.dms.SwipeRevealRow
import co.znxdnd.echotalk.ui.components.rememberBoundedImageRequest
import co.znxdnd.echotalk.utils.EchoHapticManager
import coil.compose.AsyncImage

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DmConversationRow(
    partner: User,
    thread: List<ChatMessage>,
    currentUserName: String,
    isPartnerRowTyping: Boolean,
    isArchived: Boolean,
    isPinned: Boolean,
    isMuted: Boolean = false,
    hasUnseenReaction: Boolean = false,
    isArchivedTab: Boolean,
    isSelectedInSplit: Boolean,
    isAuroraPulseList: Boolean,
    isDissolvingConv: Boolean,
    isSwipeOpen: Boolean = false,
    onSwipeOpenChange: (Boolean) -> Unit = {},
    onDissolved: () -> Unit,
    onSwipePinToggle: () -> Unit = {},
    onSwipeMuteToggle: () -> Unit = {},
    onSwipeDelete: () -> Unit,
    onSwipeArchiveToggle: () -> Unit,
    onOpenPartner: () -> Unit,
    onOpenActions: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val latestMsg = thread.lastOrNull()
    val unreadCount = thread.count { it.sender != currentUserName && it.status != "seen" }

    val previewText = when {
        isPartnerRowTyping -> "Typing..."
        latestMsg == null -> "Tap to start a conversation"
        latestMsg.isSticker -> "${latestMsg.sender}: Sticker"
        latestMsg.isGif -> "${latestMsg.sender}: GIF"
        latestMsg.isAudio -> "${latestMsg.sender}: Voice note"
        latestMsg.isDoodle -> "${latestMsg.sender}: Drawing"
        latestMsg.isMusic -> "${latestMsg.sender}: Shared a track"
        latestMsg.isChallenge -> "${latestMsg.sender}: Game challenge"
        else -> latestMsg.text.ifBlank { "Attachment" }
    }

    val containerColor = when {
        isSelectedInSplit -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        isAuroraPulseList -> MaterialTheme.colorScheme.surface.copy(alpha = 0.86f)
        else -> MaterialTheme.colorScheme.surface
    }

    val pinLabel = if (isPinned) "Unpin" else "Pin"
    val muteLabel = if (isMuted) "Unmute" else "Mute"
    val archiveLabel = if (isArchived || isArchivedTab) "Unarchive" else "Archive"

    TelegramDustDisintegrator(
        isDissolving = isDissolvingConv,
        onDissolved = onDissolved
    ) {
        SwipeRevealRow(
            itemId = partner.id,
            isOpen = isSwipeOpen,
            isPinned = isPinned,
            isMuted = isMuted,
            isArchived = isArchived || isArchivedTab,
            onOpenChange = onSwipeOpenChange,
            onPin = onSwipePinToggle,
            onMute = onSwipeMuteToggle,
            onArchive = onSwipeArchiveToggle,
            onDelete = onSwipeDelete
        ) {
            Surface(
                color = containerColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 68.dp)
                    .semantics {
                        customActions = listOf(
                            CustomAccessibilityAction(pinLabel) { onSwipePinToggle(); true },
                            CustomAccessibilityAction(muteLabel) { onSwipeMuteToggle(); true },
                            CustomAccessibilityAction(archiveLabel) { onSwipeArchiveToggle(); true },
                            CustomAccessibilityAction("Delete") { onSwipeDelete(); true }
                        )
                    }
                    .combinedClickable(
                        onClick = {
                            if (isSwipeOpen) {
                                onSwipeOpenChange(false)
                            } else {
                                onOpenPartner()
                            }
                        },
                        onLongClick = {
                            EchoHapticManager.getInstance(context).performPixelClick(view)
                            onOpenActions()
                        }
                    )
                    .testTag("dm_row_${partner.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(48.dp)) {
                        co.znxdnd.echotalk.ui.components.UserAvatar(
                            displayName = partner.name,
                            avatarUrl = partner.avatarUrl,
                            userId = partner.id,
                            size = 48.dp,
                            contentDescription = "${partner.name} avatar"
                        )

                        if (partner.online) {
                            Box(
                                modifier = Modifier
                                    .size(13.dp)
                                    .align(Alignment.BottomEnd)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.tertiary)
                                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = partner.name,
                                fontSize = 15.sp,
                                fontWeight = if (unreadCount > 0) FontWeight.Bold else FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            val flag = countryFlagForCode(partner.countryCode)
                            if (flag.isNotBlank()) {
                                Text(text = flag, fontSize = 12.sp)
                            }
                            if (isPinned) {
                                Icon(
                                    imageVector = Icons.Default.PushPin,
                                    contentDescription = "Pinned",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            if (isMuted) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsOff,
                                    contentDescription = "Muted",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }

                        Text(
                            text = previewText,
                            fontSize = 13.sp,
                            color = if (isPartnerRowTyping) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontWeight = if (unreadCount > 0 || isPartnerRowTyping) FontWeight.Medium else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (latestMsg != null && latestMsg.timestamp.isNotBlank()) {
                            Text(
                                text = latestMsg.timestamp,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (hasUnseenReaction) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.testTag("dm_row_unseen_reaction_${partner.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Favorite,
                                        contentDescription = "New reaction",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier
                                            .padding(4.dp)
                                            .size(12.dp)
                                    )
                                }
                            }
                            if (unreadCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isMuted) {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                ) {
                                    Text(
                                        text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isMuted) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.onPrimary
                                        },
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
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
