package co.znxdnd.echotalk.ui.components.discover

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.ui.components.AvatarIdentityGenerator
import co.znxdnd.echotalk.ui.components.BlueTickBadge
import co.znxdnd.echotalk.ui.components.TrustBadgesChipRow
import co.znxdnd.echotalk.ui.components.rememberBoundedImageRequest
import co.znxdnd.echotalk.ui.components.visibleAgeText
import co.znxdnd.echotalk.ui.components.visibleCountryFlag
import co.znxdnd.echotalk.ui.components.visibleCountryName
import androidx.compose.animation.core.tween
import androidx.compose.ui.platform.LocalContext
import co.znxdnd.echotalk.ui.theme.EchoMetrics
import co.znxdnd.echotalk.ui.theme.EchoMotion
import co.znxdnd.echotalk.ui.theme.EchoTypeScale
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.specialCardTint
import co.znxdnd.echotalk.utils.EchoHapticManager
import co.znxdnd.echotalk.ui.components.EchoAnimations

@Composable
fun DiscoverProfileCard(
    user: User,
    subtleHint: String? = null,
    onCardClick: () -> Unit,
    onLikeClick: () -> Unit,
    onAddFriendClick: () -> Unit,
    onChallengeClick: () -> Unit,
    isFriendActionInFlight: Boolean = false,
    isDeclined: Boolean = user.friendStatus == "declined",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val hapticManager = remember(context) { EchoHapticManager.getInstance(context) }
    var isPressed by remember { mutableStateOf(false) }
    val scaleAnim by animateFloatAsState(
        targetValue = if (isPressed && !EchoAnimations.isMotionReduced()) EchoMotion.pressedCardScale else 1.0f,
        animationSpec = tween(durationMillis = EchoMotion.pressDurationMs, easing = EchoMotion.standardEasing),
        label = "CardPressScale"
    )

    var heartPop by remember { mutableStateOf(false) }
    val heartScale by animateFloatAsState(
        targetValue = if (heartPop && !EchoAnimations.isMotionReduced()) 1.25f else 1.0f,
        animationSpec = tween(durationMillis = EchoMotion.pressDurationMs, easing = EchoMotion.standardEasing),
        finishedListener = { heartPop = false },
        label = "HeartPop"
    )

    val photoUrl = user.photos.firstOrNull() ?: user.avatarUrl

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(EchoMetrics.discoverCardAspectRatio)
            .scale(scaleAnim)
            .clip(RoundedCornerShape(20.dp))
            .background(specialCardTint())
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        isPressed = true
                        tryAwaitRelease()
                        isPressed = false
                    },
                    onTap = {
                        hapticManager.performPixelConfirm(view)
                        onCardClick()
                    }
                )
            }
    ) {
        val fallbackStyle = remember(user.id, user.name) {
            AvatarIdentityGenerator.styleFor(userId = user.id, displayName = user.name)
        }
        val fallbackInitials = remember(user.name) {
            AvatarIdentityGenerator.extractInitials(user.name)
        }
        val renderFallback: @Composable () -> Unit = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                fallbackStyle.startColor,
                                fallbackStyle.midColor,
                                fallbackStyle.endColor
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    fallbackStyle.glowColor.copy(alpha = 0.36f),
                                    Color.Transparent
                                ),
                                radius = 360f
                            )
                        )
                )
                Text(
                    text = fallbackInitials.ifBlank { "?" },
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    letterSpacing = 0.8.sp,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        if (photoUrl.isNotBlank()) {
            SubcomposeAsyncImage(
                model = rememberBoundedImageRequest(
                    data = photoUrl,
                    width = 240.dp,
                    height = 300.dp
                ),
                contentDescription = "${user.name}'s profile photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = { renderFallback() },
                error = { renderFallback() }
            )
        } else {
            renderFallback()
        }

        val isAuroraPulse = ThemeManager.colors.isAuroraPulse
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = if (isAuroraPulse) {
                            listOf(
                                Color.Transparent,
                                Color(0x181689FF),
                                Color(0x7A251B6B),
                                Color(0xC91A1252)
                            )
                        } else {
                            listOf(
                                Color.Transparent,
                                Color(0x10000000),
                                Color(0x80000000),
                                Color(0xD9000000)
                            )
                        },
                        startY = 140f
                    )
                )
        )

        val cardFlag = visibleCountryFlag(user)
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (isAuroraPulse) Color(0x99EEF9FF) else Color(0x66000000))
                .padding(horizontal = 6.dp, vertical = 3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (cardFlag.isNotBlank()) {
                    Text(text = cardFlag, fontSize = 12.sp, maxLines = 1, softWrap = false)
                }
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(
                            if (user.online) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                )
            }
        }

        if (user.audioPreviewTitle.isNotBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(CircleShape)
                    .background(if (isAuroraPulse) Color(0xA6394DFF) else Color(0x66000000))
                    .padding(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = "Has Audio Preview",
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val ageText = visibleAgeText(user)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (ageText != null) "${user.name}, $ageText" else user.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (user.isVerified) {
                    BlueTickBadge(size = 14.dp)
                }
            }

            val declaredCountry = visibleCountryName(user)
            Text(
                text = if (declaredCountry != null) "${user.handle} • $declaredCountry" else user.handle,
                fontSize = EchoTypeScale.minFontSize,
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Readable reason line directly under handle
            if (!subtleHint.isNullOrBlank()) {
                Text(
                    text = subtleHint,
                    fontSize = EchoTypeScale.minFontSize,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.92f),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("discover_card_reason_${user.id}")
                )
            }

            TrustBadgesChipRow(
                user = user,
                compact = true
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            heartPop = true
                            hapticManager.performPixelClick(view)
                            onLikeClick()
                        }
                        .testTag("discover_like_button_${user.id}"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (user.isLiked) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.45f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (user.isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Like",
                            tint = if (user.isLiked) MaterialTheme.colorScheme.error else Color.White,
                            modifier = Modifier
                                .size(16.dp)
                                .scale(heartScale)
                        )
                        Text(
                            text = "${user.likesCount}",
                            fontSize = EchoTypeScale.minFontSize,
                            fontWeight = FontWeight.Bold,
                            color = if (user.isLiked) MaterialTheme.colorScheme.onErrorContainer else Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            hapticManager.performPixelHeavyClick(view)
                            onChallengeClick()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("discover_challenge_button_${user.id}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.SportsEsports,
                                contentDescription = "1v1 Game Challenge",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    val isPending = user.friendStatus == "pending"
                    val isAccepted = user.friendStatus == "accepted" || user.isFriend
                    val friendLabel = when {
                        isFriendActionInFlight -> "Sending..."
                        isAccepted -> "✓ Friends"
                        isPending -> "Pending"
                        isDeclined -> "Declined"
                        else -> "Request"
                    }
                    val friendContainer = when {
                        isAccepted -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f)
                        isPending -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.9f)
                        isDeclined -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.9f)
                        else -> Color.White.copy(alpha = 0.24f)
                    }
                    val friendContent = when {
                        isAccepted -> MaterialTheme.colorScheme.onPrimaryContainer
                        isPending -> MaterialTheme.colorScheme.onTertiaryContainer
                        isDeclined -> MaterialTheme.colorScheme.onErrorContainer
                        else -> Color.White
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(enabled = !isFriendActionInFlight && !isAccepted) {
                                hapticManager.performPixelConfirm(view)
                                onAddFriendClick()
                            }
                            .testTag("discover_friend_button_${user.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        co.znxdnd.echotalk.ui.components.EchoPill(
                            label = friendLabel,
                            containerColor = friendContainer,
                            contentColor = friendContent,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = EchoTypeScale.minFontSize,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        }
    }
}
