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
import coil.compose.AsyncImage
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.ui.components.BlueTickBadge
import co.znxdnd.echotalk.ui.components.TrustBadgesChipRow
import co.znxdnd.echotalk.ui.components.rememberBoundedImageRequest
import co.znxdnd.echotalk.ui.components.visibleAgeText
import co.znxdnd.echotalk.ui.components.visibleCountryFlag
import co.znxdnd.echotalk.ui.components.visibleCountryName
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
    val view = LocalView.current
    var isPressed by remember { mutableStateOf(false) }
    val scaleAnim by animateFloatAsState(
        targetValue = if (isPressed && !EchoAnimations.isMotionReduced()) 0.97f else 1.0f,
        animationSpec = EchoAnimations.cardSelectionSpring,
        label = "CardPressScale"
    )

    var heartPop by remember { mutableStateOf(false) }
    val heartScale by animateFloatAsState(
        targetValue = if (heartPop && !EchoAnimations.isMotionReduced()) 1.35f else 1.0f,
        animationSpec = EchoAnimations.cardSelectionSpring,
        finishedListener = { heartPop = false },
        label = "HeartPop"
    )

    val photoUrl = user.photos.firstOrNull() ?: user.avatarUrl

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(3f / 4f)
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
                        view.performHapticFeedback(EchoHapticManager.HAPTIC_CONFIRM)
                        onCardClick()
                    }
                )
            }
    ) {
        if (photoUrl.isNotBlank()) {
            AsyncImage(
                model = rememberBoundedImageRequest(
                    data = photoUrl,
                    width = 240.dp,
                    height = 300.dp
                ),
                contentDescription = "${user.name}'s profile photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color(0xFF6366F1),
                                Color(0xFF8B5CF6),
                                Color(0xFFEC4899)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = user.name.take(2).uppercase(),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
            }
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
                    Text(text = cardFlag, fontSize = 12.sp)
                }
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (user.online) Color(0xFF10B981) else Color(0xFF9CA3AF))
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
                fontSize = 10.sp,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            TrustBadgesChipRow(
                user = user,
                compact = true
            )

            if (!subtleHint.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.White.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = subtleHint,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            heartPop = true
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onLikeClick()
                        },
                    shape = RoundedCornerShape(12.dp),
                    color = if (user.isLiked) Color(0x33EF4444) else Color(0x33000000)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (user.isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Like",
                            tint = if (user.isLiked) Color(0xFFEF4444) else Color.White,
                            modifier = Modifier
                                .size(14.dp)
                                .scale(heartScale)
                        )
                        Text(
                            text = "${user.likesCount}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                onChallengeClick()
                            },
                        shape = CircleShape,
                        color = Color(0x336366F1)
                    ) {
                        Box(
                            modifier = Modifier.padding(6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.SportsEsports,
                                contentDescription = "1v1 Game Challenge",
                                tint = Color(0xFF818CF8),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    val isPending = user.friendStatus == "pending"
                    val isAccepted = user.friendStatus == "accepted" || user.isFriend
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !isFriendActionInFlight && !isAccepted) {
                                view.performHapticFeedback(EchoHapticManager.HAPTIC_CONFIRM)
                                onAddFriendClick()
                            }
                            .testTag("discover_friend_button_${user.id}"),
                        shape = RoundedCornerShape(12.dp),
                        color = when {
                            isAccepted -> Color(0x3310B981)
                            isPending -> Color(0x33F59E0B)
                            isDeclined -> Color(0x33EF4444)
                            else -> Color(0x33FFFFFF)
                        }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when {
                                    isFriendActionInFlight -> "Sending..."
                                    isAccepted -> "✓ Friends"
                                    isPending -> "Pending"
                                    isDeclined -> "Request declined"
                                    else -> "+ Add"
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    isAccepted -> Color(0xFF10B981)
                                    isPending -> Color(0xFFFBBF24)
                                    isDeclined -> Color(0xFFFCA5A5)
                                    else -> Color.White
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
