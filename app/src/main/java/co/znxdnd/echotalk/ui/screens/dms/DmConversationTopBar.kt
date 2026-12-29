package co.znxdnd.echotalk.ui.screens.dms

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.presence.PresenceRepository
import co.znxdnd.echotalk.data.presence.PresenceRules
import co.znxdnd.echotalk.data.presence.PresenceState
import co.znxdnd.echotalk.ui.components.media.GalleryTab
import co.znxdnd.echotalk.ui.components.rememberBoundedImageRequest
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import coil.compose.AsyncImage

@Composable
internal fun DmConversationTopBar(
    activePartner: User,
    currentUserId: String,
    isPartnerTyping: Boolean,
    isPartnerBlocked: Boolean,
    isTwoPaneSplit: Boolean,
    isShortAndNarrow: Boolean,
    isAuroraPulse: Boolean,
    activeBubbleColor: Color,
    dmChatSearchActive: Boolean,
    dmChatSearchQuery: String,
    isPageTranslationOn: Boolean,
    chatRewindEnabled: Boolean,
    isChatPinned: Boolean = false,
    isChatArchived: Boolean = false,
    pinnedMessages: List<ChatMessage>,
    partnerThread: List<ChatMessage>,
    presenceRepo: PresenceRepository,
    onBack: () -> Unit,
    onViewProfile: () -> Unit,
    onAudioCall: () -> Unit,
    onVideoCall: () -> Unit,
    onToggleChatSearch: () -> Unit,
    onChatSearchQueryChange: (String) -> Unit,
    onCloseChatSearch: () -> Unit,
    onOpenSharedMedia: (GalleryTab) -> Unit,
    onToggleTranslation: (Boolean) -> Unit,
    onOpenTranslateBio: () -> Unit = {},
    onTogglePinChat: () -> Unit = {},
    onToggleArchiveChat: () -> Unit = {},
    onOpenChatTheme: () -> Unit = {},
    onOpenWallpaper: () -> Unit,
    onOpenAccentPicker: () -> Unit,
    onOpenRewindSheet: () -> Unit,
    onReportUser: () -> Unit,
    onToggleBlockUser: () -> Unit,
    onRequestDeleteChat: () -> Unit,
    onJumpToMessage: (String) -> Unit,
    onUnpinMessage: (String) -> Unit
) {
    var overflowExpanded by remember { mutableStateOf(false) }
    var partnerPresence by remember(activePartner.id) { mutableStateOf<PresenceState?>(null) }

    LaunchedEffect(activePartner.id, currentUserId) {
        if (currentUserId.isNotBlank() && activePartner.id != currentUserId) {
            presenceRepo.presenceFor(activePartner.id).onSuccess { partnerPresence = it }
        }
    }

    val statusText = when {
        isPartnerBlocked -> "Blocked"
        isPartnerTyping -> "Typing..."
        partnerPresence != null && PresenceRules.shouldShowChip(partnerPresence) -> {
            val label = PresenceRules.statusLabel(partnerPresence!!.status, partnerPresence!!.online || activePartner.online)
            if (partnerPresence!!.text.isNotBlank()) "$label · ${partnerPresence!!.text}" else label
        }
        activePartner.online -> "Online"
        else -> "Last seen recently"
    }

    Surface(
        color = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG),
        tonalElevation = if (isAuroraPulse) 0.dp else 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = if (isShortAndNarrow) 52.dp else 58.dp)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isTwoPaneSplit) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).testTag("dm_header_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to inbox", tint = MaterialTheme.colorScheme.onSurface)
                    }
                } else {
                    Spacer(modifier = Modifier.width(8.dp))
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onViewProfile)
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (activePartner.avatarUrl.isNotBlank()) {
                        AsyncImage(
                            model = rememberBoundedImageRequest(data = activePartner.avatarUrl, width = 38.dp),
                            contentDescription = "${activePartner.name} avatar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(activeBubbleColor.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = activePartner.name.firstOrNull()?.uppercase() ?: "?",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = activePartner.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isChatPinned) {
                                Icon(
                                    imageVector = Icons.Default.PushPin,
                                    contentDescription = "Pinned conversation",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp).testTag("dm_header_pinned_badge")
                                )
                            }
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPartnerTyping) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("chat_header_online_status")
                        )
                    }
                }

                IconButton(
                    onClick = onAudioCall,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).testTag("dm_audio_call_button")
                ) {
                    Icon(Icons.Default.Call, contentDescription = "Audio call", tint = MaterialTheme.colorScheme.onSurface)
                }
                IconButton(
                    onClick = onVideoCall,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).testTag("dm_video_call_button")
                ) {
                    Icon(Icons.Default.Videocam, contentDescription = "Video call", tint = MaterialTheme.colorScheme.onSurface)
                }
                Box {
                    IconButton(
                        onClick = { overflowExpanded = true },
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).testTag("dm_header_overflow_button")
                    ) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Conversation options", tint = MaterialTheme.colorScheme.onSurface)
                    }
                    DmConversationOverflowMenu(
                        expanded = overflowExpanded,
                        onDismiss = { overflowExpanded = false },
                        isPageTranslationOn = isPageTranslationOn,
                        chatRewindAvailable = chatRewindEnabled && partnerThread.isNotEmpty(),
                        isPartnerBlocked = isPartnerBlocked,
                        isPinned = isChatPinned,
                        isArchived = isChatArchived,
                        hasPartnerBio = activePartner.bio.isNotBlank(),
                        onToggleChatSearch = onToggleChatSearch,
                        onOpenSharedMedia = onOpenSharedMedia,
                        onToggleTranslation = onToggleTranslation,
                        onOpenTranslateBio = onOpenTranslateBio,
                        onTogglePinChat = onTogglePinChat,
                        onToggleArchiveChat = onToggleArchiveChat,
                        onOpenChatTheme = onOpenChatTheme,
                        onOpenWallpaper = onOpenWallpaper,
                        onOpenAccentPicker = onOpenAccentPicker,
                        onOpenRewindSheet = onOpenRewindSheet,
                        onReportUser = onReportUser,
                        onToggleBlockUser = onToggleBlockUser,
                        onRequestDeleteChat = onRequestDeleteChat
                    )
                }
            }

            AnimatedVisibility(visible = dmChatSearchActive) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = dmChatSearchQuery,
                        onValueChange = onChatSearchQueryChange,
                        singleLine = true,
                        placeholder = { Text("Search messages in this chat") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dm_chat_search_input")
                    )
                    IconButton(
                        onClick = {
                            onChatSearchQueryChange("")
                            onCloseChatSearch()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (pinnedMessages.isNotEmpty()) {
                val latestPin = pinnedMessages.last()
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onJumpToMessage(latestPin.id) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = "Pinned message",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = latestPin.text.ifBlank { "Pinned attachment" },
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onUnpinMessage(latestPin.id) }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Unpin message",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
        }
    }
}
