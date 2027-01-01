package co.znxdnd.echotalk.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import co.znxdnd.echotalk.audio.SoundEffectManager
import co.znxdnd.echotalk.companion.interaction.AnchorRole
import co.znxdnd.echotalk.companion.interaction.InteractionAnchor
import co.znxdnd.echotalk.companion.interaction.InteractiveResponseType
import co.znxdnd.echotalk.companion.interaction.registerInteractiveElement
import co.znxdnd.echotalk.companion.physics.SurfaceMaterial
import co.znxdnd.echotalk.companion.physics.SurfaceShape
import co.znxdnd.echotalk.companion.physics.registerPhysicsSurface
import co.znxdnd.echotalk.data.chat.BubbleStyle
import co.znxdnd.echotalk.data.chat.ChatDensity
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkPrimary
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.auroraGlassBorder
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import co.znxdnd.echotalk.ui.theme.specialBubbleBorder
import co.znxdnd.echotalk.utils.EchoHapticManager
import co.znxdnd.echotalk.utils.EchoHaptics
import kotlinx.coroutines.launch

/**
 * Centered Telegram-style floating date divider capsule.
 */
@Composable
fun TelegramDateDivider(text: String, modifier: Modifier = Modifier) {
    val isAuroraPulse = ThemeManager.colors.isAuroraPulse
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = echoAdaptiveSurfaceColor(
                AuroraGlassTint.BLUE,
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.86f)
            ),
            border = null
        ) {
            Text(
                text = text,
                color = if (isAuroraPulse) AuroraPulseInkPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}

/**
 * Telegram status checkmarks indicator (✓ / ✓✓).
 */
@Composable
fun TelegramStatusTicks(
    status: String,
    isOutgoing: Boolean,
    tint: Color = if (status == "seen") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier
) {
    if (!isOutgoing) return
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        when (status) {
            "sending" -> {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = "Sending",
                    tint = tint,
                    modifier = Modifier.size(12.dp)
                )
            }
            "failed" -> {
                Icon(
                    imageVector = Icons.Default.ErrorOutline,
                    contentDescription = "Failed to send",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(12.dp)
                )
            }
            "seen" -> {
                Text(
                    text = "✓✓",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = tint
                )
            }
            else -> {
                Text(
                    text = "✓",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = tint
                )
            }
        }
    }
}

/**
 * TelegramChatBubble:
 * Renders private messages with authentic Telegram visual geometry,
 * lower-right embedded timestamps, cyan status checkmarks,
 * and borderless sticker/GIF presentations.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TelegramChatBubble(
    message: ChatMessage,
    isMe: Boolean,
    bubbleColor: Color,
    displayedText: String,
    onLongPress: () -> Unit,
    onTap: () -> Unit,
    onViewOnceClick: () -> Unit,
    onLaunchGame: (String, String) -> Unit,
    onReactionClick: (String) -> Unit = {},
    messageTextSizeSp: Float = 14f,
    bubbleStyle: BubbleStyle = BubbleStyle.ROUNDED,
    chatDensity: ChatDensity = ChatDensity.COMFORTABLE,
    onRetryFailed: () -> Unit = {},
    isFirstInGroup: Boolean = true,
    isLastInGroup: Boolean = true,
    showMetadata: Boolean = true,
    musicConversationId: String? = null,
    musicPartnerId: String? = null,
    musicPartnerName: String? = null,
    onListenTogetherToggle: ((co.znxdnd.echotalk.data.model.MusicTrack) -> Unit)? = null,
    onReplyClick: ((String?) -> Unit)? = null,
    isPinned: Boolean = false,
    isBookmarked: Boolean = false,
    moodTag: co.znxdnd.echotalk.data.experience.MessageMoodTag? = null,
    onDoubleTapQuickReact: (() -> Unit)? = null,
    onReactionLongPress: ((String) -> Unit)? = null,
    onStickerTap: ((String?) -> Unit)? = null,
    isOneToOneDm: Boolean = false,
    currentUserId: String = "",
    currentUserName: String = "",
    reactorAvatarResolver: ((String) -> String?)? = null,
    quickReactionEmoji: String = "❤️",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val effectiveTextSizeSp = messageTextSizeSp.coerceAtLeast(12f)

    val (outerCorner, stackedCorner, tailCorner) = when (bubbleStyle) {
        BubbleStyle.ROUNDED -> Triple(18.dp, 10.dp, 5.dp)
        BubbleStyle.SOFT -> Triple(14.dp, 8.dp, 4.dp)
        BubbleStyle.SHARP -> Triple(6.dp, 4.dp, 2.dp)
    }

    val bubbleShape = RoundedCornerShape(
        topStart = if (!isMe && !isFirstInGroup) stackedCorner else outerCorner,
        topEnd = if (isMe && !isFirstInGroup) stackedCorner else outerCorner,
        bottomStart = when {
            isMe -> outerCorner
            isLastInGroup -> tailCorner
            else -> stackedCorner
        },
        bottomEnd = when {
            !isMe -> outerCorner
            isLastInGroup -> tailCorner
            else -> stackedCorner
        }
    )

    // Base background colors: sent uses primary (or custom tint), received uses theme card
    val themeCard = ThemeManager.colors.cardBackground
    val finalBubbleColor = if (isMe) {
        bubbleColor
    } else {
        themeCard.copy(alpha = 0.96f)
    }

    val isBrightSentBubble = isMe && bubbleColor.luminance() > 0.44f
    val textColor = when {
        isBrightSentBubble -> Color(0xFF0A1412)
        isMe -> Color.White
        else -> MaterialTheme.colorScheme.onSurface
    }

    val metaColor = when {
        isBrightSentBubble -> Color(0xFF0A1412).copy(alpha = 0.78f)
        isMe -> Color.White.copy(alpha = 0.78f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f)
    }

    var burstVisible by remember(message.id) { mutableStateOf(false) }
    val reduceMotion = EchoAnimations.isMotionReduced()
    LaunchedEffect(burstVisible) {
        if (burstVisible) {
            kotlinx.coroutines.delay(if (reduceMotion) 120L else 520L)
            burstVisible = false
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(message.id, onDoubleTapQuickReact, message.isSticker, message.stickerPackId) {
                detectTapGestures(
                    onDoubleTap = {
                        if (onDoubleTapQuickReact != null) {
                            EchoHapticManager.getInstance(context).performMessengerEmojiSelect(view, quickReactionEmoji)
                            burstVisible = true
                            onDoubleTapQuickReact()
                        }
                    },
                    onLongPress = {
                        EchoHapticManager.getInstance(context).performTelegramDmContextMenu(view)
                        onLongPress()
                    },
                    onTap = {
                        if (message.isSticker && onStickerTap != null) {
                            onStickerTap(message.stickerPackId)
                        } else {
                            onTap()
                        }
                    }
                )
            },
        contentAlignment = if (isMe) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        val maxBubbleWidth = co.znxdnd.echotalk.ui.layout.maxBubbleWidthForPane(maxWidth)
        Column(
            horizontalAlignment = if (isMe) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = maxBubbleWidth)
        ) {
            // 0. Borderless tonal music message card
            if (message.isMusic && message.musicTrack != null) {
                Column(
                    modifier = Modifier.registerPhysicsSurface(
                        surfaceId = "dm_music_card_${message.id}",
                        material = SurfaceMaterial.INTERACTIVE_CARD,
                        shape = SurfaceShape.RECTANGLE
                    ),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    message.musicTrack?.let { musicTrack ->
                        MusicChatCard(
                            track = musicTrack,
                        messageId = message.id,
                        conversationId = musicConversationId,
                        partnerId = musicPartnerId,
                        partnerName = musicPartnerName,
                        isMe = isMe,
                        onListenTogetherToggle = onListenTogetherToggle,
                        onLongPress = onLongPress
                    )
                    }
                    if (showMetadata) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.End)
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = message.timestamp,
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (isMe) {
                                TelegramStatusTicks(
                                    status = message.status,
                                    isOutgoing = true,
                                    tint = if (message.status == "seen") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // 1. STICKER MESSAGE (Telegram borderless sticker presentation)
            else if (message.isSticker) {
                if (message.isForwarded) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(bottom = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Forwarded",
                            tint = metaColor,
                            modifier = Modifier.size(10.dp)
                        )
                        Text(
                            text = if (!message.forwardedFrom.isNullOrBlank()) "Forwarded from ${message.forwardedFrom}" else "Forwarded",
                            fontSize = 10.sp,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            fontWeight = FontWeight.Medium,
                            color = metaColor
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(140.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (!message.mediaUrl.isNullOrBlank() && (message.mediaUrl.startsWith("http://") || message.mediaUrl.startsWith("https://"))) {
                        AsyncImage(
                            model = rememberBoundedImageRequest(
                                data = message.mediaUrl,
                                width = 140.dp
                            ),
                            contentDescription = message.text,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        // High quality fallback vector/emoji card
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.radialGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.15f),
                                            Color.Transparent
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = message.text.take(2).ifEmpty { "🦆" },
                                fontSize = 64.sp
                            )
                        }
                    }

                    // Floating Telegram micro-timestamp pill for stickers
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Black.copy(alpha = 0.45f),
                        border = null
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = message.timestamp,
                                fontSize = 9.sp,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            if (isMe) {
                                TelegramStatusTicks(
                                    status = message.status,
                                    isOutgoing = true,
                                    tint = if (message.status == "seen") Color(0xFF34B7F1) else Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }
            }

            // 2. GIF MESSAGE (Telegram animated looping GIF card)
            else if (message.isGif) {
                if (message.isForwarded) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(bottom = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Forwarded",
                            tint = metaColor,
                            modifier = Modifier.size(10.dp)
                        )
                        Text(
                            text = if (!message.forwardedFrom.isNullOrBlank()) "Forwarded from ${message.forwardedFrom}" else "Forwarded",
                            fontSize = 10.sp,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            fontWeight = FontWeight.Medium,
                            color = metaColor
                        )
                    }
                }
                Surface(
                    shape = bubbleShape,
                    border = specialBubbleBorder(isMe),
                    color = finalBubbleColor,
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .width(220.dp)
                        .registerPhysicsSurface(
                            surfaceId = "dm_text_bubble_gif_${message.id}",
                            material = SurfaceMaterial.INTERACTIVE_CARD,
                            shape = SurfaceShape.RECTANGLE
                        )
                        .registerInteractiveElement(
                            elementId = "dm_text_bubble_gif_${message.id}",
                            isInteractive = true,
                            isGrabbable = true,
                            isPullable = true,
                            isSittable = true,
                            anchors = listOf(
                                InteractionAnchor("gif_bubble_${message.id}_sit", AnchorRole.SIT_SPOT, 0.5f, 0f),
                                InteractionAnchor("gif_bubble_${message.id}_hang", AnchorRole.HANG_EDGE, 0.14f, 0f),
                                InteractionAnchor("gif_bubble_${message.id}_peek", AnchorRole.PEEK_CORNER, 0.9f, 0f)
                            ),
                            responseType = InteractiveResponseType.ELASTIC_NUDGE,
                            isSafeForAutonomousPlay = true
                        )
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                        ) {
                            if (!message.mediaUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = rememberBoundedImageRequest(
                                        data = message.mediaUrl,
                                        width = 220.dp,
                                        height = 150.dp
                                    ),
                                    contentDescription = message.text,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.DarkGray),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = "🎬 GIF", color = Color.White, fontSize = 24.sp)
                                }
                            }

                            // Telegram "GIF" badge pill at top-left
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(6.dp),
                                shape = RoundedCornerShape(6.dp),
                                color = Color.Black.copy(alpha = 0.55f),
                                border = null
                            ) {
                                Text(
                                    text = "GIF",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }

                            // Lower-right timestamp on GIF
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = Color.Black.copy(alpha = 0.55f),
                                border = null
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = message.timestamp,
                                        fontSize = 9.sp,
                                        color = Color.White
                                    )
                                    if (isMe) {
                                        TelegramStatusTicks(
                                            status = message.status,
                                            isOutgoing = true,
                                            tint = if (message.status == "seen") Color(0xFF34B7F1) else Color.White
                                        )
                                    }
                                }
                            }
                        }

                        if (message.text.isNotBlank() && !message.text.startsWith("GIF:")) {
                            Text(
                                text = message.text,
                                color = textColor,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // 3. STANDARD BUBBLE: TEXT, AUDIO, DOODLE, GAME, VIEW-ONCE
            else {
                Surface(
                    shape = bubbleShape,
                    border = specialBubbleBorder(isMe),
                    color = finalBubbleColor,
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .wrapContentSize()
                        .registerPhysicsSurface(
                            surfaceId = "dm_text_bubble_${message.id}",
                            material = SurfaceMaterial.INTERACTIVE_CARD,
                            shape = SurfaceShape.RECTANGLE
                        )
                        .registerInteractiveElement(
                            elementId = "dm_text_bubble_${message.id}",
                            isInteractive = true,
                            isGrabbable = true,
                            isPullable = true,
                            isSittable = true,
                            anchors = listOf(
                                InteractionAnchor("dm_bubble_${message.id}_sit", AnchorRole.SIT_SPOT, 0.5f, 0f),
                                InteractionAnchor("dm_bubble_${message.id}_hang", AnchorRole.HANG_EDGE, 0.15f, 0f),
                                InteractionAnchor("dm_bubble_${message.id}_peek", AnchorRole.PEEK_CORNER, 0.88f, 0f)
                            ),
                            responseType = InteractiveResponseType.ELASTIC_NUDGE,
                            isSafeForAutonomousPlay = true
                        )
                ) {
                    val contentPadH = if (chatDensity == ChatDensity.COMPACT) 10.dp else 11.dp
                    val contentPadV = if (chatDensity == ChatDensity.COMPACT) 4.dp else 7.dp
                    Column(
                        modifier = Modifier.padding(horizontal = contentPadH, vertical = contentPadV)
                    ) {

                        // FORWARDED HEADER
                        if (message.isForwarded) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(bottom = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Forwarded",
                                    tint = if (isMe) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = if (!message.forwardedFrom.isNullOrBlank()) "Forwarded from ${message.forwardedFrom}" else "Forwarded message",
                                    fontSize = 11.sp,
                                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isMe) Color.White.copy(alpha = 0.90f) else MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        // QUOTED REPLY PREVIEW (structured fields or legacy inline prefix fallback)
                        val legacyParsedReply = remember(displayedText, message.replyToSender) {
                            if (!message.replyToSender.isNullOrBlank()) {
                                Triple(message.replyToSender, message.replyToText.orEmpty(), displayedText)
                            } else if (displayedText.startsWith("Replying to ")) {
                                val newlineIdx = displayedText.indexOf('\n')
                                val header = if (newlineIdx > 0) displayedText.substring(0, newlineIdx) else ""
                                val rest = if (newlineIdx > 0 && newlineIdx + 1 < displayedText.length) displayedText.substring(newlineIdx + 1) else displayedText
                                val colonIdx = header.indexOf(':')
                                if (colonIdx > 12) {
                                    val senderLabel = header.substring(12, colonIdx).trim()
                                    val quoteSnippet = header.substring(colonIdx + 1).trim().trim('"')
                                    Triple(senderLabel, quoteSnippet, rest)
                                } else null
                            } else null
                        }
                        if (legacyParsedReply != null) {
                            val (rSender, rSnippet, _) = legacyParsedReply
                            Row(
                                modifier = Modifier
                                    .padding(bottom = 6.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (isMe) Color.White.copy(alpha = 0.14f)
                                        else MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                                    )
                                    .clickable(enabled = onReplyClick != null) {
                                        onReplyClick?.invoke(message.replyToId)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(2.5.dp)
                                        .height(26.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(if (isMe) Color.White else MaterialTheme.colorScheme.primary)
                                )
                                Column {
                                    Text(
                                        text = rSender,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isMe) Color.White else MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (rSnippet.isNotBlank()) {
                                        Text(
                                            text = rSnippet,
                                            fontSize = 11.sp,
                                            color = metaColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // VIEW-ONCE ENCRYPTED FLAME
                        if (message.isViewOnce) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onViewOnceClick() }
                                    .padding(vertical = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(if (message.viewed) Color.Gray else Color(0xFFEF4444)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.LocalFireDepartment,
                                        contentDescription = "View Once",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = if (message.viewed) "Burned Photo" else "View Once Photo",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = textColor
                                    )
                                    Text(
                                        text = if (message.viewed) "Opened" else "Tap to reveal (self-destructs)",
                                        fontSize = 10.sp,
                                        color = metaColor
                                    )
                                }
                            }
                        }

                        // DOODLE CANVAS ARTWORK
                        else if (message.isDoodle) {
                            if (message.safetyRemoved) {
                                Text(
                                    text = "[Media removed by Safety Review]",
                                    color = metaColor,
                                    fontSize = 12.sp,
                                    modifier = Modifier
                                        .padding(vertical = 4.dp)
                                        .testTag("bubble_safety_removed_text")
                                )
                            } else {
                                var recipientRevealedDoodle by remember(message.id) { mutableStateOf(false) }
                                val shouldBlurDoodle = message.safetyBlurred && !isMe && !recipientRevealedDoodle
                                Column(
                                    modifier = Modifier.padding(bottom = 4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Brush,
                                            contentDescription = null,
                                            tint = if (isMe) Color.White else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "🎨 Studio Artwork",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textColor
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    val safeDoodleUrl = message.mediaUrl?.takeIf {
                                        it.isNotBlank() &&
                                            (it.startsWith("/") || it.startsWith("http") || it.startsWith("content://") || it.startsWith("file://"))
                                    }
                                    var recipientRevealedDoodle by remember(message.id) { mutableStateOf(false) }
                                    val shouldBlurDoodle = message.safetyBlurred && !isMe && !recipientRevealedDoodle
                                    Box(
                                        modifier = Modifier
                                            .size(width = 210.dp, height = 140.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color.Black.copy(alpha = 0.25f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (safeDoodleUrl != null && !shouldBlurDoodle) {
                                            val doodleModel = if (safeDoodleUrl.startsWith("/")) java.io.File(safeDoodleUrl) else safeDoodleUrl
                                            AsyncImage(
                                                model = rememberBoundedImageRequest(
                                                    data = doodleModel,
                                                    width = 210.dp,
                                                    height = 140.dp
                                                ),
                                                contentDescription = message.text,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else if (shouldBlurDoodle) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Color.Black.copy(alpha = 0.78f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Button(
                                                    onClick = { recipientRevealedDoodle = true },
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("bubble_safety_view_button")
                                                ) {
                                                    Text("View")
                                                }
                                            }
                                        } else {
                                            Text(
                                                text = "🖌️ Custom Drawing",
                                                color = Color.White.copy(alpha = 0.8f),
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 1v1 GAME CHALLENGE INLINE CARD
                        else if (message.isChallenge && message.challengeData != null) {
                            val challenge = message.challengeData
                            val challengeScope = rememberCoroutineScope()
                            var challengeActionState by remember(message.id, challenge.status) { mutableStateOf(challenge.status) }
                            var isBusy by remember { mutableStateOf(false) }
                            var challengeError by remember { mutableStateOf<String?>(null) }

                            Column(
                                modifier = Modifier
                                    .padding(vertical = 4.dp)
                                    .widthIn(min = 195.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFFBBF24)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("♟️", fontSize = 16.sp)
                                    }
                                    Column {
                                        Text(
                                            text = challenge.gameTitle.ifBlank { "Grandmaster Chess" },
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = textColor
                                        )
                                        Text(
                                            text = "1v1 Casual • ${challenge.timeControlLabel.ifBlank { "5+0 Blitz" }} • ${challenge.preferredColor.replaceFirstChar { it.uppercase() }}",
                                            fontSize = 10.sp,
                                            color = metaColor
                                        )
                                    }
                                }

                                val activeChallengeError = challengeError
                                if (!activeChallengeError.isNullOrBlank()) {
                                    Text(
                                        text = activeChallengeError,
                                        fontSize = 10.sp,
                                        color = Color(0xFFFCA5A5)
                                    )
                                }

                                val isPendingRemote = !isMe && challenge.challengeId.isNotBlank() && challengeActionState == "pending"
                                if (isPendingRemote) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                isBusy = true
                                                challengeError = null
                                                challengeScope.launch {
                                                    val res = co.znxdnd.echotalk.data.remote.ChessOnlineRepository.getInstance()
                                                        .acceptOrDeclineChallenge(challengeId = challenge.challengeId, action = "accept")
                                                    isBusy = false
                                                    res.onSuccess { (_, gameDto) ->
                                                        challengeActionState = "accepted"
                                                        if (gameDto != null) {
                                                            co.znxdnd.echotalk.data.remote.ChessOnlineRepository.getInstance()
                                                                .setPendingNavigation(
                                                                    co.znxdnd.echotalk.data.remote.PendingChessNavigation(
                                                                        challengeId = challenge.challengeId,
                                                                        gameId = gameDto.id,
                                                                        opponentName = challenge.challenger
                                                                    )
                                                                )
                                                        }
                                                        onLaunchGame(challenge.gameId.ifBlank { "chess" }, challenge.challenger)
                                                    }.onFailure { err ->
                                                        challengeError = err.message ?: "Challenge unavailable"
                                                    }
                                                }
                                            },
                                            enabled = !isBusy,
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(if (isBusy) "..." else "Accept", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                isBusy = true
                                                challengeError = null
                                                challengeScope.launch {
                                                    co.znxdnd.echotalk.data.remote.ChessOnlineRepository.getInstance()
                                                        .acceptOrDeclineChallenge(challengeId = challenge.challengeId, action = "decline")
                                                    isBusy = false
                                                    challengeActionState = "declined"
                                                }
                                            },
                                            enabled = !isBusy,
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Decline", fontSize = 11.sp, color = textColor)
                                        }
                                    }
                                } else {
                                    val btnLabel = when (challengeActionState) {
                                        "declined" -> "Declined"
                                        "expired" -> "Expired"
                                        "accepted" -> "⚔️ Open Live Match"
                                        else -> "⚔️ Play Match"
                                    }
                                    Button(
                                        onClick = {
                                            if (challenge.challengeId.isNotBlank()) {
                                                co.znxdnd.echotalk.data.remote.ChessOnlineRepository.getInstance()
                                                    .setPendingNavigation(
                                                        co.znxdnd.echotalk.data.remote.PendingChessNavigation(
                                                            challengeId = challenge.challengeId,
                                                            opponentName = if (isMe) challenge.opponent else challenge.challenger
                                                        )
                                                    )
                                            }
                                            onLaunchGame(challenge.gameId.ifBlank { "chess" }, challenge.challenger)
                                        },
                                        enabled = challengeActionState != "declined" && challengeActionState != "expired",
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isMe) Color.White.copy(alpha = 0.25f) else MaterialTheme.colorScheme.primary
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("chat_challenge_play_button")
                                    ) {
                                        Text(btnLabel, fontSize = 12.sp, color = Color.White)
                                    }

                                    if (challengeActionState != "declined" && challengeActionState != "expired") {
                                        OutlinedButton(
                                            onClick = {
                                                co.znxdnd.echotalk.data.remote.ChessOnlineRepository.getInstance()
                                                    .setPendingNavigation(
                                                        co.znxdnd.echotalk.data.remote.PendingChessNavigation(
                                                            challengeId = challenge.challengeId.takeIf { it.isNotBlank() },
                                                            gameId = challenge.gameId.ifBlank { "chess" },
                                                            opponentName = if (isMe) challenge.opponent else challenge.challenger,
                                                            isSpectator = true
                                                        )
                                                    )
                                                onLaunchGame(challenge.gameId.ifBlank { "chess" }, challenge.challenger)
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("chat_challenge_spectate_button")
                                        ) {
                                            Icon(
                                                Icons.Default.Visibility,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                                tint = textColor
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Spectate Match", fontSize = 12.sp, color = textColor)
                                        }
                                    }
                                }
                            }
                        }

                        // AUDIO WAVEFORM NOTE
                        else if (message.isAudio) {
                            VoiceNotePlayer(
                                duration = message.audioDuration ?: "0:12",
                                waveform = message.audioWaveform,
                                isSentByMe = isMe,
                                audioSeed = message.id,
                                audioFilePath = message.mediaUrl,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                            val transcriptText = remember(message) {
                                co.znxdnd.echotalk.audio.AudioTranscriptionEngine.getTranscript(message)
                            }
                            var showTranscript by remember(message.id) {
                                mutableStateOf(false)
                            }
                            if (transcriptText.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isMe) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .padding(top = 2.dp, bottom = 4.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                                            showTranscript = !showTranscript
                                        }
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Subtitles,
                                                contentDescription = null,
                                                tint = if (isMe) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = if (showTranscript) "Hide transcript" else "Transcript preview",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isMe) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        AnimatedVisibility(visible = showTranscript) {
                                            Text(
                                                text = transcriptText,
                                                fontSize = 11.5.sp,
                                                color = textColor,
                                                modifier = Modifier.padding(top = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // STANDARD / STUDIO PHOTO + TEXT MESSAGE WITH EMBEDDED TIMESTAMP & TICKS
                        else {
                            if (message.safetyRemoved) {
                                Text(
                                    text = "[Media removed by Safety Review]",
                                    color = metaColor,
                                    fontSize = effectiveTextSizeSp.sp,
                                    lineHeight = (effectiveTextSizeSp + 5f).sp,
                                    modifier = Modifier
                                        .padding(bottom = 2.dp)
                                        .testTag("bubble_safety_removed_text")
                                )
                            } else {
                                val safePhotoUrl = message.mediaUrl?.takeIf {
                                    it.isNotBlank() &&
                                        (it.startsWith("/") || it.startsWith("http") || it.startsWith("content://") || it.startsWith("file://"))
                                }
                                if (safePhotoUrl != null) {
                                    var recipientRevealedPhoto by remember(message.id) { mutableStateOf(false) }
                                    val shouldBlurPhoto = message.safetyBlurred && !isMe && !recipientRevealedPhoto
                                    val adaptiveLayout = co.znxdnd.echotalk.ui.layout.LocalAdaptiveLayout.current
                                    val bubbleMediaHeight = if (adaptiveLayout.isShortAndNarrow) 118.dp else 170.dp
                                    val bubbleMediaMaxWidth = if (adaptiveLayout.isShortAndNarrow) 180.dp else 240.dp
                                    Box(
                                        modifier = Modifier
                                            .widthIn(max = bubbleMediaMaxWidth)
                                            .height(bubbleMediaHeight)
                                            .clip(RoundedCornerShape(12.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (!shouldBlurPhoto) {
                                            val isVideoAttachment = remember(safePhotoUrl) {
                                                co.znxdnd.echotalk.data.media.MediaImportFormatting.isVideoReference(safePhotoUrl)
                                            }
                                            if (isVideoAttachment) {
                                                co.znxdnd.echotalk.ui.components.media.ChatVideoThumbnailCard(
                                                    mediaUrl = safePhotoUrl,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                val chatPhotoModel = if (safePhotoUrl.startsWith("/")) java.io.File(safePhotoUrl) else safePhotoUrl
                                                SubcomposeAsyncImage(
                                                    model = rememberBoundedImageRequest(
                                                        data = chatPhotoModel,
                                                        width = bubbleMediaMaxWidth,
                                                        height = bubbleMediaHeight
                                                    ),
                                                contentDescription = message.text,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            loading = {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.25f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(22.dp),
                                                        strokeWidth = 2.dp,
                                                        color = if (isMe) Color.White else MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            },
                                            error = {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.BrokenImage,
                                                        contentDescription = "Media unavailable",
                                                        tint = metaColor
                                                    )
                                                }
                                            }
                                            )
                                            }
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Color.Black.copy(alpha = 0.82f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Button(
                                                    onClick = { recipientRevealedPhoto = true },
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("bubble_safety_view_button")
                                                ) {
                                                    Text("View")
                                                }
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                                val renderedBodyText = if (message.replyToSender.isNullOrBlank() && displayedText.startsWith("Replying to ")) {
                                    val newlineIdx = displayedText.indexOf('\n')
                                    if (newlineIdx > 0 && newlineIdx + 1 < displayedText.length) {
                                        displayedText.substring(newlineIdx + 1)
                                    } else displayedText
                                } else displayedText
                                Text(
                                    text = renderedBodyText,
                                    color = textColor,
                                    fontSize = effectiveTextSizeSp.sp,
                                    lineHeight = (effectiveTextSizeSp + 5f).sp,
                                    modifier = Modifier.padding(bottom = 2.dp)
                                )
                            }
                        }

                        // Embedded Lower-Right Metadata (Timestamp + Checkmarks at end of group or urgent states)
                        if (showMetadata || message.status == "sending" || message.status == "failed" || message.isViewOnce) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .padding(top = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (isPinned) {
                                    Icon(
                                        imageVector = Icons.Default.PushPin,
                                        contentDescription = "Pinned",
                                        tint = metaColor,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                                if (isBookmarked) {
                                    Icon(
                                        imageVector = Icons.Default.Bookmark,
                                        contentDescription = "Bookmarked",
                                        tint = metaColor,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                                Text(
                                    text = if (message.status == "sending") "Sending..." else message.timestamp,
                                    fontSize = 10.sp,
                                    color = metaColor
                                )
                                if (isMe) {
                                    TelegramStatusTicks(
                                        status = message.status,
                                        isOutgoing = true,
                                        tint = if (message.status == "seen") Color(0xFF34B7F1) else metaColor
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Accessible Retry Action when a message failed to send
            if (isMe && message.status == "failed") {
                Spacer(modifier = Modifier.height(3.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onRetryFailed() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Retry sending message",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Failed • Tap to retry",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            if (moodTag != null) {
                Spacer(modifier = Modifier.height(3.dp))
                co.znxdnd.echotalk.ui.components.part4.MessageMoodChip(tag = moodTag)
            }

            // Attached Emoji Reactions Row (Telegram bubble footer)
            val positiveReactions = remember(message.reactions) {
                message.reactions.filterValues { it > 0 }
            }
            if (positiveReactions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    positiveReactions.forEach { (emoji, count) ->
                        val reactors = message.userReactions[emoji].orEmpty()
                        val isMine = co.znxdnd.echotalk.data.chat.MessageReactionRules.isMine(
                            reactors = reactors,
                            currentUserId = currentUserId,
                            currentUserName = currentUserName
                        )
                        val pillBg = if (isMine) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                        val pillBorder = if (isMine) {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
                        } else {
                            null
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = pillBg,
                            border = pillBorder,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .combinedClickable(
                                    onClick = { onReactionClick(emoji) },
                                    onLongClick = {
                                        if (onReactionLongPress != null) onReactionLongPress(emoji)
                                    }
                                )
                                .testTag("reaction_pill_${message.id}_$emoji")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(text = emoji, fontSize = 13.sp)
                                if (isOneToOneDm && reactors.isNotEmpty() && reactorAvatarResolver != null) {
                                    Row(horizontalArrangement = Arrangement.spacedBy((-5).dp)) {
                                        reactors.take(2).forEach { reactorKey ->
                                            UserAvatar(
                                                displayName = reactorKey,
                                                avatarUrl = reactorAvatarResolver(reactorKey).orEmpty(),
                                                userId = reactorKey,
                                                size = 16.dp,
                                                contentDescription = "$reactorKey reacted $emoji"
                                            )
                                        }
                                    }
                                } else if (count > 1) {
                                    Text(
                                        text = "$count",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isMine) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = burstVisible,
            enter = scaleIn(initialScale = 0.35f) + fadeIn(),
            exit = scaleOut(targetScale = 1.6f) + fadeOut(),
            modifier = Modifier.align(if (isMe) Alignment.CenterEnd else Alignment.CenterStart)
        ) {
            Text(
                text = quickReactionEmoji,
                fontSize = 42.sp,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
        }
    }
}
