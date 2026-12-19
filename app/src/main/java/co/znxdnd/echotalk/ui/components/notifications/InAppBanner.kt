package co.znxdnd.echotalk.ui.components.notifications

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.audio.SoundEffectManager
import co.znxdnd.echotalk.data.notifications.BannerThrottle
import co.znxdnd.echotalk.data.notifications.LocalCategorySettings
import co.znxdnd.echotalk.data.notifications.NotificationCategory
import co.znxdnd.echotalk.data.notifications.NotificationLocalSettings
import co.znxdnd.echotalk.data.notifications.NotificationPreferencesRow
import co.znxdnd.echotalk.data.notifications.NotificationRealtime
import co.znxdnd.echotalk.data.notifications.NotificationRepository
import co.znxdnd.echotalk.data.notifications.NotificationRow
import co.znxdnd.echotalk.data.notifications.NotificationRules
import co.znxdnd.echotalk.data.notifications.SoundKind
import co.znxdnd.echotalk.ui.theme.activeSpecialPalette
import co.znxdnd.echotalk.ui.theme.springPress
import co.znxdnd.echotalk.utils.EchoHapticManager
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.roundToInt

/**
 * Top slim banner host that listens to bannerCandidates from NotificationRealtime,
 * checks all suppression gates (throttle, local category banner setting, quiet hours, focus mode,
 * snoozed conversation, currently active conversation, previews enabled), and renders
 * a 4-second auto-dismissing banner that slides in with 180 ms.
 */
@Composable
fun InAppBannerHost(
    activePartnerId: String?,
    activeRoomId: String?,
    onOpenNotification: (NotificationRow) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val repository = remember { NotificationRepository.getInstance() }
    val localSettings = remember { NotificationLocalSettings.getInstance(context) }
    val realtime = remember { NotificationRealtime.getInstance(context) }
    val throttle = remember { BannerThrottle() }

    var currentBanner by remember { mutableStateOf<NotificationRow?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        realtime.bannerCandidates.collect { candidate ->
            val nowMillis = System.currentTimeMillis()
            val category = candidate.categoryEnum
            if (!NotificationRules.allowsBannerForCategory(category)) return@collect

            val prefs = repository.preferences.value
            val isCategoryEnabled = prefs.categories[category.key] != false
            if (!isCategoryEnabled) return@collect

            val localCat = localSettings.getCategorySettings(category)
            if (!localCat.banner) return@collect

            val groupKey = candidate.groupKey ?: candidate.targetId ?: candidate.actorId
            val isCall = category == NotificationCategory.CALL

            // Quiet hours check
            val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
            val minuteOfDay = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)
            val quietNow = prefs.quietEnabled && NotificationRules.isWithinQuietMinutes(
                minuteOfDay,
                prefs.quietStart,
                prefs.quietEnd
            )

            // Focus mode check
            val muteUntil = repository.muteUntilMillis.value
            val focusActive = muteUntil != null && muteUntil > nowMillis

            if (!isCall && (quietNow || focusActive)) return@collect

            // Snoozed conversation check
            val conversationId = candidate.targetId ?: candidate.actorId
            if (!conversationId.isNullOrBlank() && localSettings.isConversationSnoozed(conversationId, nowMillis)) {
                return@collect
            }

            // Already looking at conversation check
            if (!conversationId.isNullOrBlank()) {
                val isViewingDMs = activePartnerId != null && (activePartnerId == conversationId || activePartnerId == candidate.actorId)
                val isViewingRoom = activeRoomId != null && activeRoomId == conversationId
                if (isViewingDMs || isViewingRoom) {
                    return@collect
                }
            }

            // Throttle check
            if (!throttle.allow(category, groupKey, nowMillis)) {
                return@collect
            }

            throttle.record(category, groupKey, nowMillis)

            // Play sound and vibration
            val soundKind = NotificationRules.soundFor(
                category = category,
                profile = prefs.soundProfile,
                quietNow = quietNow,
                focusActive = focusActive,
                localSoundOn = localCat.sound
            )
            if (soundKind == SoundKind.SOFT || soundKind == SoundKind.CLASSIC) {
                runCatching { SoundEffectManager.getInstance(context).playReceiveMessage() }
            }
            val vibSpec = NotificationRules.vibrationFor(
                profile = prefs.vibrationProfile,
                quietNow = quietNow,
                focusActive = focusActive,
                isCall = isCall
            )
            if (vibSpec.pulseCount > 0) {
                runCatching {
                    EchoHapticManager.getInstance(context).vibratePattern(
                        vibSpec.toWaveformTimings()
                    )
                }
            }

            currentBanner = candidate
            dragOffsetY = 0f
        }
    }

    LaunchedEffect(currentBanner?.id) {
        val banner = currentBanner ?: return@LaunchedEffect
        delay(4_000L)
        if (currentBanner?.id == banner.id) {
            currentBanner = null
        }
    }

    val banner = currentBanner
    AnimatedVisibility(
        visible = banner != null,
        enter = slideInVertically(
            animationSpec = tween(180),
            initialOffsetY = { -it }
        ) + fadeIn(animationSpec = tween(180)),
        exit = slideOutVertically(
            animationSpec = tween(180),
            targetOffsetY = { -it }
        ) + fadeOut(animationSpec = tween(180)),
        modifier = modifier
    ) {
        if (banner != null) {
            val prefs = repository.preferences.value
            val isFriendAccepted = banner.targetType == "friend_accepted" || banner.groupKey?.contains("accepted") == true
            val verificationApproved = when {
                banner.groupKey?.contains("reject") == true || banner.priority == "rejected" -> false
                banner.groupKey?.contains("approve") == true || banner.priority == "approved" -> true
                else -> null
            }
            val rawTitle = NotificationRules.groupTitle(
                category = banner.categoryEnum,
                actorName = banner.actorName,
                count = banner.unreadCount,
                friendAccepted = isFriendAccepted,
                verificationApproved = verificationApproved,
                announcementTitle = banner.actorName
            )
            val displayTitle = NotificationRules.lockScreenText(
                category = banner.categoryEnum,
                previewsEnabled = prefs.previewsEnabled,
                title = rawTitle
            )

            val palette = activeSpecialPalette()
            val cardBg = palette?.card ?: MaterialTheme.colorScheme.surfaceContainerHigh
            val draggableState = rememberDraggableState { delta ->
                if (delta < 0) {
                    dragOffsetY += delta
                    if (dragOffsetY < -80f) {
                        currentBanner = null
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .offset { IntOffset(0, dragOffsetY.roundToInt()) }
                    .draggable(
                        state = draggableState,
                        orientation = Orientation.Vertical,
                        onDragStopped = {
                            if (dragOffsetY < -40f) {
                                currentBanner = null
                            } else {
                                dragOffsetY = 0f
                            }
                        }
                    )
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cardBg,
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .springPress()
                        .clickable {
                            val target = banner
                            currentBanner = null
                            onOpenNotification(target)
                        }
                        .testTag("in_app_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        NotificationAvatarWithBadge(
                            category = banner.categoryEnum,
                            actorName = if (prefs.previewsEnabled) banner.actorName else null,
                            verificationApproved = verificationApproved,
                            modifier = Modifier.size(36.dp)
                        )

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayTitle,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Tap to open",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(
                            onClick = { currentBanner = null },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("in_app_banner_dismiss_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss banner",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
