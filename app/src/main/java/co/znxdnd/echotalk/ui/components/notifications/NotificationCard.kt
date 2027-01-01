package co.znxdnd.echotalk.ui.components.notifications

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.PersonAddAlt
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.notifications.NotificationCategory
import co.znxdnd.echotalk.data.notifications.NotificationRow
import co.znxdnd.echotalk.ui.components.GradientInitialsAvatar
import co.znxdnd.echotalk.data.notifications.NotificationRules
import co.znxdnd.echotalk.data.remote.SupabaseMappers
import co.znxdnd.echotalk.ui.theme.activeSpecialPalette
import co.znxdnd.echotalk.ui.theme.springPress

@Composable
fun NotificationCard(
    row: NotificationRow,
    onOpenTarget: (NotificationRow) -> Unit,
    onAcceptRequest: (NotificationRow) -> Unit = {},
    onDeclineRequest: (NotificationRow) -> Unit = {},
    onCallBack: (NotificationRow) -> Unit = {},
    onDismissCall: (NotificationRow) -> Unit = {},
    isProcessing: Boolean = false,
    modifier: Modifier = Modifier
) {
    val category = row.categoryEnum
    val nowMillis = remember { System.currentTimeMillis() }
    val rowMillis = remember(row.updatedAt, row.createdAt) {
        SupabaseMappers.parseIsoMillis(row.updatedAt ?: row.createdAt) ?: nowMillis
    }
    val timeLabel = remember(rowMillis) {
        NotificationRules.relativeTime(nowMillis, rowMillis)
    }

    val isFriendAccepted = row.targetType == "friend_accepted" || row.groupKey?.contains("accepted") == true
    val isFriendDeclined = row.targetType == "friend_declined" || row.groupKey?.contains("declined") == true
    val verificationApproved = when {
        row.groupKey?.contains("reject") == true || row.priority == "rejected" -> false
        row.groupKey?.contains("approve") == true || row.priority == "approved" -> true
        else -> null
    }

    val title = remember(category, row.actorName, row.unreadCount, isFriendAccepted, verificationApproved) {
        NotificationRules.groupTitle(
            category = category,
            actorName = row.actorName,
            count = row.unreadCount,
            friendAccepted = isFriendAccepted,
            verificationApproved = verificationApproved,
            announcementTitle = row.actorName
        )
    }

    val talkBackDesc = remember(title, row.unreadCount, timeLabel, row.isUnread) {
        val unreadPrefix = if (row.isUnread) "Unread. " else ""
        if (row.unreadCount > 1) {
            "$unreadPrefix$title, ${row.unreadCount} messages, $timeLabel"
        } else {
            "$unreadPrefix$title, $timeLabel"
        }
    }

    AnimatedVisibility(
        visible = true,
        enter = fadeIn(animationSpec = tween(180)) + slideInVertically(
            animationSpec = tween(180),
            initialOffsetY = { it / 4 }
        )
    ) {
        val palette = activeSpecialPalette()
        val cardBg = palette?.card ?: MaterialTheme.colorScheme.surfaceContainerLow
        val shape = RoundedCornerShape(20.dp)

        Surface(
            shape = shape,
            color = cardBg,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            modifier = modifier
                .fillMaxWidth()
                .clip(shape)
                .springPress()
                .clickable { onOpenTarget(row) }
                .semantics { contentDescription = talkBackDesc }
                .testTag("notification_card_${row.id}")
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                if (row.isHighPriority) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .fillMaxHeight()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.tertiary
                                    )
                                )
                            )
                            .testTag("notification_card_priority_strip")
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    NotificationAvatarWithBadge(
                        category = category,
                        actorName = row.actorName,
                        verificationApproved = verificationApproved
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (row.isUnread) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                            .testTag("notification_card_unread_dot")
                                    )
                                }
                                Text(
                                    text = title,
                                    fontSize = 14.sp,
                                    fontWeight = if (row.isUnread) FontWeight.Bold else FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            Text(
                                text = timeLabel,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }

                        when (category) {
                            NotificationCategory.MESSAGE -> {
                                Text(
                                    text = "Open to read",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onOpenTarget(row) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("notification_open_button_${row.id}")
                                    ) {
                                        Text("Open", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            NotificationCategory.MESSAGE_REQUEST -> {
                                when {
                                    isFriendAccepted -> {
                                        Text(
                                            text = "You're now friends",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Button(
                                            onClick = { onOpenTarget(row) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("notification_say_hello_button_${row.id}")
                                        ) {
                                            Text("Open chat", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    isFriendDeclined -> {
                                        Text(
                                            text = "Request declined",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.testTag("notification_request_declined_${row.id}")
                                        )
                                    }
                                    else -> {
                                        Text(
                                            text = "${row.actorName ?: "Someone"} wants to message you",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { if (!isProcessing) onAcceptRequest(row) },
                                                enabled = !isProcessing,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("notification_accept_request_button_${row.id}")
                                            ) {
                                                Text(
                                                    if (isProcessing) "Working..." else "Accept",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = { if (!isProcessing) onDeclineRequest(row) },
                                                enabled = !isProcessing,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("notification_decline_request_button_${row.id}")
                                            ) {
                                                Text("Decline", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }

                            NotificationCategory.CALL -> {
                                val isVideo = row.targetType.contains("video") || row.priority.contains("video")
                                Text(
                                    text = if (isVideo) "Incoming video call" else "Missed voice call",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onCallBack(row) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("notification_call_back_button_${row.id}")
                                    ) {
                                        Text("Call back", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { onDismissCall(row) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("notification_dismiss_call_button_${row.id}")
                                    ) {
                                        Text("Dismiss", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            NotificationCategory.FRIEND -> {
                                when {
                                    isFriendAccepted -> {
                                        Text(
                                            text = "You're now friends",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Button(
                                            onClick = { onOpenTarget(row) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("notification_say_hello_button_${row.id}")
                                        ) {
                                            Text("Say hello", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    isFriendDeclined -> {
                                        Text(
                                            text = "Request declined",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.testTag("notification_request_declined_${row.id}")
                                        )
                                    }
                                    else -> {
                                        Text(
                                            text = "${row.actorName ?: "Someone"} sent you a friend request",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { if (!isProcessing) onAcceptRequest(row) },
                                                enabled = !isProcessing,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("notification_accept_friend_button_${row.id}")
                                            ) {
                                                Text(
                                                    if (isProcessing) "Working..." else "Accept",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = { if (!isProcessing) onDeclineRequest(row) },
                                                enabled = !isProcessing,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("notification_decline_friend_button_${row.id}")
                                            ) {
                                                Text("Decline", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }

                            NotificationCategory.VERIFICATION -> {
                                val reason = row.targetId?.takeIf { it.isNotBlank() && it != "verification" }
                                    ?: row.groupKey?.substringAfter("reason:", "")?.takeIf { it.isNotBlank() }
                                if (!reason.isNullOrBlank() && verificationApproved == false) {
                                    Text(
                                        text = "Reason: $reason",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.error,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Button(
                                    onClick = { onOpenTarget(row) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("notification_view_verification_button_${row.id}")
                                ) {
                                    Text("View", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            NotificationCategory.FORUM -> {
                                Text(
                                    text = "New reply in a discussion you follow",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Button(
                                    onClick = { onOpenTarget(row) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("notification_open_forum_button_${row.id}")
                                ) {
                                    Text("Open", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            NotificationCategory.LETTER -> {
                                Text(
                                    text = "New letter from ${row.actorName ?: "Someone"}",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Button(
                                    onClick = { onOpenTarget(row) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("notification_open_letter_button_${row.id}")
                                ) {
                                    Text("Open", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            NotificationCategory.COMMUNITY -> {
                                Text(
                                    text = "New event in a community you joined",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Button(
                                    onClick = { onOpenTarget(row) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("notification_view_community_button_${row.id}")
                                ) {
                                    Text("View", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            NotificationCategory.SYSTEM -> {
                                Text(
                                    text = "Announcement from the EchoTalks team",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationAvatarWithBadge(
    category: NotificationCategory,
    actorName: String?,
    verificationApproved: Boolean?,
    modifier: Modifier = Modifier
) {
    val initial = actorName?.trim()?.firstOrNull()?.uppercaseChar()?.toString() ?: "E"
    val categoryIcon = categoryCornerIcon(category)

    Box(
        modifier = modifier.size(44.dp),
        contentAlignment = Alignment.Center
    ) {
        if (category == NotificationCategory.VERIFICATION) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.VerifiedUser,
                    contentDescription = "Verification status",
                    tint = if (verificationApproved == false) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(22.dp)
                )
            }
        } else if (category == NotificationCategory.SYSTEM) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Campaign,
                    contentDescription = "Announcement",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
        } else {
            GradientInitialsAvatar(
                displayName = actorName.orEmpty(),
                userId = actorName.orEmpty(),
                size = 42.dp,
                fontSize = 15.sp
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(18.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .padding(2.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = categoryIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(10.dp)
            )
        }
    }
}

fun categoryCornerIcon(category: NotificationCategory): ImageVector = when (category) {
    NotificationCategory.MESSAGE -> Icons.Default.ChatBubbleOutline
    NotificationCategory.MESSAGE_REQUEST -> Icons.Default.PersonAddAlt
    NotificationCategory.CALL -> Icons.Default.Call
    NotificationCategory.FRIEND -> Icons.Default.Group
    NotificationCategory.VERIFICATION -> Icons.Default.VerifiedUser
    NotificationCategory.FORUM -> Icons.Default.Forum
    NotificationCategory.LETTER -> Icons.Default.MailOutline
    NotificationCategory.COMMUNITY -> Icons.Default.Event
    NotificationCategory.SYSTEM -> Icons.Default.Campaign
}
