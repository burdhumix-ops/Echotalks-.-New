package co.znxdnd.echotalk.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.SoundEffectConstants
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkPrimary
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.auroraGlassBorder
import co.znxdnd.echotalk.ui.theme.auroraGlassColor
import co.znxdnd.echotalk.utils.EchoHapticManager
import co.znxdnd.echotalk.utils.PoliteSoundSynthesizer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * MessengerFloatingTray: iOS-Style Frosted Long-Press Popup Window with Facebook Messenger Emoji Bar.
 *
 * Features:
 * 1. 100% Facebook Messenger Style Emoji Tray: Staggered pop-in spring entrance, touch & hold growth scaling.
 * 2. iOS-Style Frosted Glass Action Window: Compact rounded card with SF-style colored icons and hairline dividers.
 * 3. Dynamic Color Feedback:
 *    - Pressing any standard action (Edit, Copy, Translate, Reply, Forward) illuminates the icon and row **GREEN** (#10B981)
 *      with Google Pixel confirmation haptics.
 *    - Pressing **Unsend** illuminates the icon and row **RED** (#EF4444) with Google Pixel deletion thud haptics.
 * 4. Actions: Unsend (user messages only), Edit (user text messages), Copy, Translate, Reply, Forward.
 * 5. Strict adherence: Never mentions "vaporize" or "vaporizing" anywhere.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MessengerFloatingTray(
    message: ChatMessage,
    isMe: Boolean = false,
    onReactionSelect: (String) -> Unit,
    onReply: () -> Unit,
    onForward: () -> Unit = {},
    onCopy: () -> Unit,
    onEdit: () -> Unit = {},
    onUnsend: () -> Unit = {},
    onDelete: () -> Unit = {},
    onTranslate: () -> Unit,
    isTranslated: Boolean = false,
    onSaveMoment: (() -> Unit)? = null,
    onPin: (() -> Unit)? = null,
    isPinned: Boolean = false,
    onBookmark: (() -> Unit)? = null,
    isBookmarked: Boolean = false,
    onTagMood: (() -> Unit)? = null,
    onReplyLater: (() -> Unit)? = null,
    onReport: (() -> Unit)? = null,
    onPlayMusic: (() -> Unit)? = null,
    onSaveToSaved: (() -> Unit)? = null,
    onAddToProfile: (() -> Unit)? = null,
    entitlements: co.znxdnd.echotalk.premium.Entitlements = co.znxdnd.echotalk.premium.Entitlements.FREE,
    onOpenPremium: (() -> Unit)? = null,
    usageCounts: Map<String, Int> = emptyMap(),
    quickReactionEmoji: String = "❤️",
    allowedReactionEmojis: List<String>? = null,
    reactionsEnabled: Boolean = true,
    onReactionLongPress: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    val hapticManager = remember { EchoHapticManager.getInstance(context) }
    val emojis = remember(usageCounts, quickReactionEmoji, allowedReactionEmojis) {
        co.znxdnd.echotalk.data.chat.MessageReactionRules.orderedQuickBarEmojis(
            usageCounts = usageCounts,
            maxCount = 6,
            allowedEmojis = allowedReactionEmojis,
            quickReactionEmoji = quickReactionEmoji
        )
    }
    var showExtraReactions by remember { mutableStateOf(false) }
    var emojiSearchQuery by remember { mutableStateOf("") }
    val searchableEmojis = remember(emojiSearchQuery, allowedReactionEmojis) {
        val base = co.znxdnd.echotalk.data.chat.EmojiCatalog.search(emojiSearchQuery).map { it.emoji }
        if (!allowedReactionEmojis.isNullOrEmpty()) base.filter { it in allowedReactionEmojis } else base
    }
    val isAuroraPulse = ThemeManager.colors.isAuroraPulse

    // Entrance Spring: cubic-bezier(0.175, 0.885, 0.32, 1.275) over 220ms
    val cubicEasing = CubicBezierEasing(0.175f, 0.885f, 0.32f, 1.275f)
    var isEntering by remember { mutableStateOf(false) }
    var isClosing by remember { mutableStateOf(false) }

    // Staggered emoji launch count: 0 -> 7
    var revealedEmojiCount by remember { mutableIntStateOf(0) }

    // Active pressed action key for interactive green/red color flash
    var activePressedActionId by remember { mutableStateOf<String?>(null) }

    val reduceMotion = EchoAnimations.isMotionReduced()
    LaunchedEffect(Unit) {
        isEntering = true
        PoliteSoundSynthesizer.playPopSound()
        if (reduceMotion) {
            revealedEmojiCount = emojis.size
        } else {
            // Sequential staggered emoji pop-up: stagger 0.03s (30ms)
            for (i in 1..emojis.size) {
                revealedEmojiCount = i
                hapticManager.performPixelTick(view)
                try { view.playSoundEffect(SoundEffectConstants.CLICK) } catch (_: Exception) {}
                delay(30)
            }
        }
    }

    val trayScale by animateFloatAsState(
        targetValue = if (reduceMotion) 1.0f else if (isClosing) 0.82f else if (isEntering) 1.0f else 0.88f,
        animationSpec = if (reduceMotion) tween(0) else if (isClosing) tween(150) else tween(220, easing = cubicEasing),
        finishedListener = {
            if (isClosing) onDismiss()
        },
        label = "trayScale"
    )

    val trayAlpha by animateFloatAsState(
        targetValue = if (isClosing) 0f else if (isEntering) 1.0f else 0f,
        animationSpec = tween(if (reduceMotion) 0 else if (isClosing) 150 else 200),
        label = "trayAlpha"
    )

    fun dismissWithAnimation() {
        if (!isClosing) {
            isClosing = true
        }
    }

    // Handles action click with green/red visual transition and exact Google Pixel haptics
    fun handleActionClick(actionId: String, onExecute: () -> Unit) {
        if (activePressedActionId != null || isClosing) return
        activePressedActionId = actionId

        if (actionId == "unsend" || actionId == "delete") {
            // Unsend / Delete -> Red visual flash + Pixel Thud
            hapticManager.performPixelThud(view)
        } else {
            // Standard action -> Green visual flash + Pixel Confirm
            hapticManager.performPixelConfirm(view)
        }

        coroutineScope.launch {
            delay(120) // 120ms smooth visual feedback
            onExecute()
            dismissWithAnimation()
        }
    }

    Dialog(
        onDismissRequest = { dismissWithAnimation() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { dismissWithAnimation() },
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = trayScale
                        scaleY = trayScale
                        alpha = trayAlpha
                    }
                    .padding(horizontal = 28.dp)
                    .widthIn(max = 280.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { /* prevent dismiss */ },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Tier 1: Telegram/Messenger-style Frosted Glass Emoji Reaction Bar (most-used first, tap = short anim, hold = big anim)
                if (reactionsEnabled) {
                    Surface(
                        shape = RoundedCornerShape(32.dp),
                        color = if (isAuroraPulse) auroraGlassColor(AuroraGlassTint.DIALOG) else Color(0xF20F172A),
                        border = if (isAuroraPulse) auroraGlassBorder(1f, AuroraGlassTint.DIALOG)
                        else BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                        shadowElevation = if (isAuroraPulse) 10.dp else 18.dp,
                        tonalElevation = if (isAuroraPulse) 0.dp else 8.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            emojis.forEachIndexed { index, emoji ->
                                val isRevealed = revealedEmojiCount > index
                                val emojiScale by animateFloatAsState(
                                    targetValue = if (isRevealed) 1.0f else 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    ),
                                    label = "emojiScale_$emoji"
                                )

                                val interactionSource = remember { MutableInteractionSource() }
                                val isPressed by interactionSource.collectIsPressedAsState()
                                val pressScale by animateFloatAsState(
                                    targetValue = if (isPressed) 1.45f else 1.0f,
                                    animationSpec = spring(dampingRatio = 0.45f),
                                    label = "pressScale_$emoji"
                                )

                                LaunchedEffect(isPressed) {
                                    if (isPressed) {
                                        hapticManager.performPixelTick(view)
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(38.dp)
                                        .testTag("tray_reaction_${index}")
                                        .semantics { contentDescription = "React $emoji" }
                                        .graphicsLayer {
                                            scaleX = emojiScale * pressScale
                                            scaleY = emojiScale * pressScale
                                            alpha = if (isRevealed) 1f else 0f
                                        }
                                        .clip(CircleShape)
                                        .combinedClickable(
                                            interactionSource = interactionSource,
                                            indication = null,
                                            onClick = {
                                                hapticManager.performMessengerEmojiSelect(view, emoji)
                                                try { view.playSoundEffect(SoundEffectConstants.CLICK) } catch (_: Exception) {}
                                                onReactionSelect(emoji)
                                                dismissWithAnimation()
                                            },
                                            onLongClick = {
                                                hapticManager.performMessengerEmojiBurst(view)
                                                try { view.playSoundEffect(SoundEffectConstants.CLICK) } catch (_: Exception) {}
                                                if (onReactionLongPress != null) {
                                                    onReactionLongPress(emoji)
                                                } else {
                                                    onReactionSelect(emoji)
                                                }
                                                dismissWithAnimation()
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = emoji,
                                        fontSize = 19.sp
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(34.dp)
                                    .testTag("tray_reaction_more")
                                    .semantics {
                                        contentDescription = if (showExtraReactions) "Collapse reactions" else "More reactions"
                                    }
                                    .clip(CircleShape)
                                    .clickable {
                                        hapticManager.performPixelTick(view)
                                        showExtraReactions = !showExtraReactions
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (showExtraReactions) "▴" else "▾",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isAuroraPulse) MaterialTheme.colorScheme.primary else Color.White
                                )
                            }
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(visible = showExtraReactions) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = if (isAuroraPulse) auroraGlassColor(AuroraGlassTint.DIALOG) else Color(0xF20F172A),
                            border = if (isAuroraPulse) auroraGlassBorder(1f, AuroraGlassTint.DIALOG)
                            else BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tray_expanded_emoji_panel")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = emojiSearchQuery,
                                    onValueChange = { emojiSearchQuery = it },
                                    placeholder = { Text("Search emoji", fontSize = 12.sp) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White,
                                        unfocusedTextColor = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White,
                                        focusedContainerColor = Color.White.copy(alpha = 0.08f),
                                        unfocusedContainerColor = Color.White.copy(alpha = 0.06f),
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = Color.White.copy(alpha = 0.2f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("tray_emoji_search_input")
                                )
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(6),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 180.dp),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    items(searchableEmojis) { extra ->
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .combinedClickable(
                                                    onClick = {
                                                        hapticManager.performMessengerEmojiSelect(view, extra)
                                                        onReactionSelect(extra)
                                                        dismissWithAnimation()
                                                    },
                                                    onLongClick = {
                                                        hapticManager.performMessengerEmojiBurst(view)
                                                        if (onReactionLongPress != null) onReactionLongPress(extra) else onReactionSelect(extra)
                                                        dismissWithAnimation()
                                                    }
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(text = extra, fontSize = 19.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (isAuroraPulse) auroraGlassColor(AuroraGlassTint.DIALOG) else Color(0xD90F172A),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                    ) {
                        Text(
                            text = "Reactions are turned off in this group",
                            fontSize = 12.sp,
                            color = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White.copy(alpha = 0.78f),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }

                // Tier 2: iOS-Style Frosted Glass Action Window Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isAuroraPulse) auroraGlassColor(AuroraGlassTint.BLUE) else Color(0xEB162032), // Deep frosted midnight slate
                    border = if (isAuroraPulse) auroraGlassBorder(1f, AuroraGlassTint.BLUE)
                    else BorderStroke(1.dp, Color(0x3D38BDF8)), // Subtle glowing border
                    shadowElevation = if (isAuroraPulse) 12.dp else 24.dp,
                    tonalElevation = if (isAuroraPulse) 0.dp else 10.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        val isMusicMessage = message.isMusic && message.musicTrack != null
                        if (isMusicMessage) {
                            if (onPlayMusic != null) {
                                IosActionRowItem(
                                    actionId = "play_music",
                                    label = "Play",
                                    icon = Icons.Default.PlayArrow,
                                    defaultIconColor = MaterialTheme.colorScheme.primary,
                                    defaultContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                    isActionPressed = activePressedActionId == "play_music",
                                    isAuroraPulse = isAuroraPulse,
                                    onClick = { handleActionClick("play_music", onPlayMusic) }
                                )
                                IosActionDivider(isAuroraPulse)
                            }
                            val saveAction = onSaveToSaved ?: onBookmark
                            if (saveAction != null) {
                                IosActionRowItem(
                                    actionId = "save_music",
                                    label = if (isBookmarked) "Remove from Saved messages" else "Save to Saved messages",
                                    icon = if (isBookmarked) Icons.Default.BookmarkBorder else Icons.Default.Bookmark,
                                    defaultIconColor = MaterialTheme.colorScheme.secondary,
                                    defaultContainerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                                    isActionPressed = activePressedActionId == "save_music",
                                    isAuroraPulse = isAuroraPulse,
                                    onClick = { handleActionClick("save_music", saveAction) }
                                )
                                IosActionDivider(isAuroraPulse)
                            }
                            val addToProfileAction = onAddToProfile?.takeIf {
                                message.musicTrack?.isOnlineOnly == false
                            }
                            if (addToProfileAction != null) {
                                IosActionRowItem(
                                    actionId = "add_to_profile",
                                    label = "Add to profile",
                                    icon = Icons.Default.MusicNote,
                                    defaultIconColor = MaterialTheme.colorScheme.primary,
                                    defaultContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                    isActionPressed = activePressedActionId == "add_to_profile",
                                    isAuroraPulse = isAuroraPulse,
                                    onClick = { handleActionClick("add_to_profile", addToProfileAction) }
                                )
                                IosActionDivider(isAuroraPulse)
                            }
                            IosActionRowItem(
                                actionId = "forward",
                                label = "Forward",
                                icon = Icons.AutoMirrored.Filled.ArrowForward,
                                defaultIconColor = MaterialTheme.colorScheme.tertiary,
                                defaultContainerColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f),
                                isActionPressed = activePressedActionId == "forward",
                                isAuroraPulse = isAuroraPulse,
                                onClick = { handleActionClick("forward", onForward) }
                            )
                            IosActionDivider(isAuroraPulse)
                            IosActionRowItem(
                                actionId = "reply",
                                label = "Reply",
                                icon = Icons.AutoMirrored.Filled.Reply,
                                defaultIconColor = MaterialTheme.colorScheme.primary,
                                defaultContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                isActionPressed = activePressedActionId == "reply",
                                isAuroraPulse = isAuroraPulse,
                                onClick = { handleActionClick("reply", onReply) }
                            )
                            if (isMe) {
                                IosActionDivider(isAuroraPulse)
                                IosActionRowItem(
                                    actionId = "unsend",
                                    label = "Delete",
                                    icon = Icons.Default.DeleteOutline,
                                    defaultIconColor = MaterialTheme.colorScheme.error,
                                    defaultContainerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                                    isActionPressed = activePressedActionId == "unsend",
                                    isUnsend = true,
                                    isAuroraPulse = isAuroraPulse,
                                    onClick = { handleActionClick("unsend", onUnsend) }
                                )
                            } else {
                                IosActionDivider(isAuroraPulse)
                                IosActionRowItem(
                                    actionId = "delete",
                                    label = "Delete",
                                    icon = Icons.Default.DeleteOutline,
                                    defaultIconColor = MaterialTheme.colorScheme.error,
                                    defaultContainerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                                    isActionPressed = activePressedActionId == "delete",
                                    isUnsend = true,
                                    isAuroraPulse = isAuroraPulse,
                                    onClick = { handleActionClick("delete", onDelete) }
                                )
                            }
                            if (onReport != null) {
                                IosActionDivider(isAuroraPulse)
                                IosActionRowItem(
                                    actionId = "report",
                                    label = "Report",
                                    icon = Icons.Default.Flag,
                                    defaultIconColor = MaterialTheme.colorScheme.error,
                                    defaultContainerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                                    isActionPressed = activePressedActionId == "report",
                                    isAuroraPulse = isAuroraPulse,
                                    onClick = { handleActionClick("report", onReport) }
                                )
                            }
                        } else {
                            val isTextEditable = isMe && message.mediaUrl.isNullOrBlank() && !message.isSticker && !message.isAudio

                            // 1. Edit (Only for user text messages)
                            if (isTextEditable) {
                                IosActionRowItem(
                                    actionId = "edit",
                                    label = "Edit",
                                    icon = Icons.Default.Edit,
                                    defaultIconColor = if (isAuroraPulse) Color(0xFF0284C7) else Color(0xFF38BDF8),
                                    defaultContainerColor = Color(0x2638BDF8),
                                    isActionPressed = activePressedActionId == "edit",
                                    isAuroraPulse = isAuroraPulse,
                                    onClick = {
                                        handleActionClick("edit", onEdit)
                                    }
                                )
                                IosActionDivider(isAuroraPulse)
                            }

                            // 2. Reply
                            IosActionRowItem(
                                actionId = "reply",
                                label = "Reply",
                                icon = Icons.AutoMirrored.Filled.Reply,
                                defaultIconColor = Color(0xFF0EA5E9),
                                defaultContainerColor = Color(0x260EA5E9),
                                isActionPressed = activePressedActionId == "reply",
                                isAuroraPulse = isAuroraPulse,
                                onClick = {
                                    handleActionClick("reply", onReply)
                                }
                            )
                            IosActionDivider(isAuroraPulse)

                            // 3. Copy
                            IosActionRowItem(
                                actionId = "copy",
                                label = "Copy Text",
                                icon = Icons.Default.ContentCopy,
                                defaultIconColor = if (isAuroraPulse) Color(0xFF4F46E5) else Color(0xFF818CF8),
                                defaultContainerColor = Color(0x26818CF8),
                                isActionPressed = activePressedActionId == "copy",
                                isAuroraPulse = isAuroraPulse,
                                onClick = {
                                    handleActionClick("copy") {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("DM", message.text))
                                        Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                                        onCopy()
                                    }
                                }
                            )
                            IosActionDivider(isAuroraPulse)

                            // 4. Translate / Show original
                            IosActionRowItem(
                                actionId = "translate",
                                label = if (isTranslated) "Show original" else "Translate",
                                icon = Icons.Default.Translate,
                                defaultIconColor = if (isAuroraPulse) Color(0xFF047857) else Color(0xFF10B981),
                                defaultContainerColor = Color(0x2610B981),
                                isActionPressed = activePressedActionId == "translate",
                                isAuroraPulse = isAuroraPulse,
                                onClick = {
                                    handleActionClick("translate", onTranslate)
                                }
                            )
                            IosActionDivider(isAuroraPulse)

                            // 5. Forward
                            IosActionRowItem(
                                actionId = "forward",
                                label = "Forward",
                                icon = Icons.AutoMirrored.Filled.ArrowForward,
                                defaultIconColor = if (isAuroraPulse) Color(0xFF7C3AED) else Color(0xFFA78BFA),
                                defaultContainerColor = Color(0x26A78BFA),
                                isActionPressed = activePressedActionId == "forward",
                                isAuroraPulse = isAuroraPulse,
                                onClick = {
                                    handleActionClick("forward", onForward)
                                }
                            )

                            if (onSaveMoment != null) {
                                IosActionDivider(isAuroraPulse)
                                IosActionRowItem(
                                    actionId = "save_moment",
                                    label = "Save Moment",
                                    icon = Icons.Default.Star,
                                    defaultIconColor = if (isAuroraPulse) Color(0xFF0284C7) else Color(0xFF38BDF8),
                                    defaultContainerColor = Color(0x2638BDF8),
                                    isActionPressed = activePressedActionId == "save_moment",
                                    isAuroraPulse = isAuroraPulse,
                                    onClick = {
                                        handleActionClick("save_moment", onSaveMoment)
                                    }
                                )
                            }

                            if (onPin != null) {
                                IosActionDivider(isAuroraPulse)
                                IosActionRowItem(
                                    actionId = "pin",
                                    label = if (isPinned) "Unpin Message" else "Pin Message",
                                    icon = Icons.Default.PushPin,
                                    defaultIconColor = if (isAuroraPulse) Color(0xFFEAB308) else Color(0xFFFBBF24),
                                    defaultContainerColor = Color(0x26FBBF24),
                                    isActionPressed = activePressedActionId == "pin",
                                    isAuroraPulse = isAuroraPulse,
                                    onClick = {
                                        handleActionClick("pin", onPin)
                                    }
                                )
                            }

                            if (onBookmark != null) {
                                IosActionDivider(isAuroraPulse)
                                IosActionRowItem(
                                    actionId = "bookmark",
                                    label = if (isBookmarked) "Remove Bookmark" else "Bookmark Message",
                                    icon = if (isBookmarked) Icons.Default.BookmarkBorder else Icons.Default.Bookmark,
                                    defaultIconColor = if (isAuroraPulse) Color(0xFF0D9488) else Color(0xFF14B8A6),
                                    defaultContainerColor = Color(0x2614B8A6),
                                    isActionPressed = activePressedActionId == "bookmark",
                                    isAuroraPulse = isAuroraPulse,
                                    onClick = {
                                        handleActionClick("bookmark", onBookmark)
                                    }
                                )
                            }

                            if (onTagMood != null) {
                                IosActionDivider(isAuroraPulse)
                                IosActionRowItem(
                                    actionId = "tag_mood",
                                    label = "Mood Tag",
                                    icon = Icons.Default.Star,
                                    defaultIconColor = Color(0xFFA78BFA),
                                    defaultContainerColor = Color(0x26A78BFA),
                                    isActionPressed = activePressedActionId == "tag_mood",
                                    isAuroraPulse = isAuroraPulse,
                                    onClick = {
                                        handleActionClick("tag_mood", onTagMood)
                                    }
                                )
                            }

                            if (onReplyLater != null) {
                                IosActionDivider(isAuroraPulse)
                                IosActionRowItem(
                                    actionId = "reply_later",
                                    label = "Reply Later",
                                    icon = Icons.Default.BookmarkBorder,
                                    defaultIconColor = Color(0xFF38BDF8),
                                    defaultContainerColor = Color(0x2638BDF8),
                                    isActionPressed = activePressedActionId == "reply_later",
                                    isAuroraPulse = isAuroraPulse,
                                    onClick = {
                                        handleActionClick("reply_later", onReplyLater)
                                    }
                                )
                            }

                            // 6. Unsend (Only for messages sent by the user) or Delete
                            if (isMe) {
                                IosActionDivider(isAuroraPulse)
                                IosActionRowItem(
                                    actionId = "unsend",
                                    label = "Unsend Message",
                                    icon = Icons.AutoMirrored.Filled.Undo,
                                    defaultIconColor = if (isAuroraPulse) Color(0xFFDC2626) else Color(0xFFEF4444),
                                    defaultContainerColor = Color(0x26EF4444),
                                    isActionPressed = activePressedActionId == "unsend",
                                    isUnsend = true,
                                    isAuroraPulse = isAuroraPulse,
                                    onClick = {
                                        handleActionClick("unsend", onUnsend)
                                    }
                                )
                            } else {
                                if (onReport != null) {
                                    IosActionDivider(isAuroraPulse)
                                    IosActionRowItem(
                                        actionId = "report",
                                        label = "Report Message",
                                        icon = Icons.Default.Flag,
                                        defaultIconColor = if (isAuroraPulse) Color(0xFFD97706) else Color(0xFFFBBF24),
                                        defaultContainerColor = Color(0x26F59E0B),
                                        isActionPressed = activePressedActionId == "report",
                                        isAuroraPulse = isAuroraPulse,
                                        onClick = {
                                            handleActionClick("report", onReport)
                                        }
                                    )
                                }
                                IosActionDivider(isAuroraPulse)
                                IosActionRowItem(
                                    actionId = "delete",
                                    label = "Delete for Me",
                                    icon = Icons.Default.DeleteOutline,
                                    defaultIconColor = if (isAuroraPulse) Color(0xFFBE123C) else Color(0xFFFB7185),
                                    defaultContainerColor = Color(0x26FB7185),
                                    isActionPressed = activePressedActionId == "delete",
                                    isUnsend = true,
                                    isAuroraPulse = isAuroraPulse,
                                    onClick = {
                                        handleActionClick("delete", onDelete)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Hairline iOS Divider between action rows.
 */
@Composable
private fun IosActionDivider(isAuroraPulse: Boolean = false) {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 14.dp),
        thickness = 0.5.dp,
        color = if (isAuroraPulse) AuroraPulseInkPrimary.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.08f)
    )
}

/**
 * iOS-Style Action Row Item with SF-style colored icon and dynamic GREEN/RED state shift.
 */
@Composable
private fun IosActionRowItem(
    actionId: String,
    label: String,
    icon: ImageVector,
    defaultIconColor: Color,
    defaultContainerColor: Color,
    isActionPressed: Boolean,
    isUnsend: Boolean = false,
    isAuroraPulse: Boolean = false,
    onClick: () -> Unit
) {
    // Dynamic color shift:
    // If user presses any normal action -> shifts to GREEN (#10B981)
    // If user presses unsend / delete -> shifts to RED (#EF4444)
    val targetIconColor = when {
        isActionPressed && isUnsend -> Color.White
        isActionPressed -> Color.White
        else -> defaultIconColor
    }

    val targetContainerColor = when {
        isActionPressed && isUnsend -> Color(0xFFEF4444) // Solid Vibrant Red
        isActionPressed -> Color(0xFF10B981) // Solid Luminous Green
        else -> defaultContainerColor
    }

    val targetRowBg = when {
        isActionPressed && isUnsend -> Color(0x33EF4444)
        isActionPressed -> Color(0x3310B981)
        else -> Color.Transparent
    }

    val targetTextColor = when {
        isActionPressed && isUnsend -> if (isAuroraPulse) Color(0xFF991B1B) else Color(0xFFFCA5A5)
        isActionPressed -> if (isAuroraPulse) Color(0xFF065F46) else Color(0xFF86EFAC)
        isUnsend -> if (isAuroraPulse) Color(0xFFB91C1C) else Color(0xFFF87171)
        isAuroraPulse -> AuroraPulseInkPrimary
        else -> Color.White
    }

    val animatedIconColor by animateColorAsState(targetValue = targetIconColor, animationSpec = tween(120), label = "iconColor_$actionId")
    val animatedContainerColor by animateColorAsState(targetValue = targetContainerColor, animationSpec = tween(120), label = "containerColor_$actionId")
    val animatedRowBg by animateColorAsState(targetValue = targetRowBg, animationSpec = tween(120), label = "rowBg_$actionId")
    val animatedTextColor by animateColorAsState(targetValue = targetTextColor, animationSpec = tween(120), label = "textColor_$actionId")

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = animatedRowBg
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                fontSize = 13.5.sp,
                fontWeight = if (isActionPressed || isUnsend) FontWeight.SemiBold else FontWeight.Medium,
                color = animatedTextColor
            )

            // SF-style colored icon badge
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(animatedContainerColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = animatedIconColor,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
