package co.znxdnd.echotalk.ui.screens.requests

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.model.FriendRequestCardItem
import co.znxdnd.echotalk.data.model.PartitionedFriendRequests
import co.znxdnd.echotalk.data.model.RequestOutcome
import co.znxdnd.echotalk.data.model.RequestTimeFormatter
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.repository.CrewLoadState
import co.znxdnd.echotalk.ui.components.rememberBoundedImageRequest
import coil.compose.AsyncImage

private enum class RequestSubTab { RECEIVED, SENT }
private enum class PendingConfirmAction { ACCEPT, DECLINE, CANCEL }

private data class ConfirmDialogState(
    val item: FriendRequestCardItem,
    val action: PendingConfirmAction
)

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun MessageRequestsHub(
    partitioned: PartitionedFriendRequests,
    searchQuery: String,
    crewLoadState: CrewLoadState,
    crewLoadError: String?,
    inFlightIds: Set<String>,
    dmPermissions: String,
    privacySyncError: String?,
    bottomClearance: Dp,
    onRetryLoad: () -> Unit,
    onAccept: (String) -> Unit,
    onDecline: (String) -> Unit,
    onCancel: (String) -> Unit,
    onOpenPartner: (User) -> Unit,
    onUpdateDmPermissions: (String) -> Unit,
    onDismissPrivacyError: () -> Unit,
    modifier: Modifier = Modifier,
    ghostMode: Boolean = false,
    showOnlineStatus: Boolean = true,
    onUpdateGhostMode: (Boolean) -> Unit = {},
    onUpdateShowOnlineStatus: (Boolean) -> Unit = {}
) {
    var selectedTab by remember { mutableStateOf(RequestSubTab.RECEIVED) }
    var confirmState by remember { mutableStateOf<ConfirmDialogState?>(null) }

    val filterList: (List<FriendRequestCardItem>) -> List<FriendRequestCardItem> = { list ->
        if (searchQuery.isBlank()) list
        else list.filter {
            it.user.name.contains(searchQuery, ignoreCase = true) ||
                it.user.handle.contains(searchQuery, ignoreCase = true)
        }
    }

    val pendingItems = remember(partitioned, selectedTab, searchQuery) {
        filterList(if (selectedTab == RequestSubTab.RECEIVED) partitioned.receivedPending else partitioned.sentPending)
    }
    val doneItems = remember(partitioned, selectedTab, searchQuery) {
        filterList(if (selectedTab == RequestSubTab.RECEIVED) partitioned.receivedDone else partitioned.sentDone)
    }

    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
        isRefreshing = crewLoadState == CrewLoadState.LOADING,
        onRefresh = onRetryLoad,
        modifier = modifier
            .fillMaxSize()
            .testTag("message_requests_pull_refresh")
    ) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("message_requests_hub"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = bottomClearance + 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "requests_privacy_quick_card") {
            RequestPrivacyQuickCard(
                dmPermissions = dmPermissions,
                ghostMode = ghostMode,
                showOnlineStatus = showOnlineStatus,
                privacySyncError = privacySyncError,
                onSelectPermission = onUpdateDmPermissions,
                onToggleGhostMode = onUpdateGhostMode,
                onToggleShowOnlineStatus = onUpdateShowOnlineStatus,
                onDismissError = onDismissPrivacyError
            )
        }

        item(key = "requests_subtab_switcher") {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == RequestSubTab.RECEIVED,
                    onClick = { selectedTab = RequestSubTab.RECEIVED },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("requests_tab_received")
                ) {
                    Text("Received (${partitioned.receivedPending.size})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                SegmentedButton(
                    selected = selectedTab == RequestSubTab.SENT,
                    onClick = { selectedTab = RequestSubTab.SENT },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("requests_tab_sent")
                ) {
                    Text("Sent (${partitioned.sentPending.size})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        if (crewLoadState == CrewLoadState.LOADING && pendingItems.isEmpty() && doneItems.isEmpty()) {
            item(key = "requests_loading") {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        } else if (crewLoadState == CrewLoadState.ERROR && pendingItems.isEmpty() && doneItems.isEmpty()) {
            item(key = "requests_error") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = crewLoadError ?: "Could not load requests.",
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = onRetryLoad,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("requests_error_retry_button")
                    ) { Text("Retry") }
                }
            }
        } else if (pendingItems.isEmpty() && doneItems.isEmpty()) {
            item(key = "requests_empty_state") {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp, horizontal = 16.dp).testTag("requests_empty_state"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (selectedTab == RequestSubTab.RECEIVED) {
                            "No incoming message requests right now."
                        } else {
                            "No sent message requests yet."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            if (pendingItems.isNotEmpty()) {
                item(key = "requests_pending_header") {
                    Text(
                        text = "Pending (${pendingItems.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(pendingItems, key = { "pending_${it.user.id}" }, contentType = { "request_card" }) { item ->
                    RequestItemCard(
                        item = item,
                        isReceived = selectedTab == RequestSubTab.RECEIVED,
                        isInFlight = inFlightIds.contains(item.user.id),
                        onOpenPartner = { onOpenPartner(item.user) },
                        onAcceptClick = { confirmState = ConfirmDialogState(item, PendingConfirmAction.ACCEPT) },
                        onDeclineClick = { confirmState = ConfirmDialogState(item, PendingConfirmAction.DECLINE) },
                        onCancelClick = { confirmState = ConfirmDialogState(item, PendingConfirmAction.CANCEL) }
                    )
                }
            }
            if (doneItems.isNotEmpty()) {
                item(key = "requests_done_header") {
                    Text(
                        text = "Done (${doneItems.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                items(doneItems, key = { "done_${it.user.id}_${it.outcome.name}" }, contentType = { "request_card_done" }) { item ->
                    RequestItemCard(
                        item = item,
                        isReceived = selectedTab == RequestSubTab.RECEIVED,
                        isInFlight = inFlightIds.contains(item.user.id),
                        onOpenPartner = { onOpenPartner(item.user) },
                        onAcceptClick = {},
                        onDeclineClick = {},
                        onCancelClick = {}
                    )
                }
            }
        }
    }
    }

    confirmState?.let { pending ->
        val personName = pending.item.user.name
        val title = when (pending.action) {
            PendingConfirmAction.ACCEPT -> "Accept request from $personName?"
            PendingConfirmAction.DECLINE -> "Decline request from $personName?"
            PendingConfirmAction.CANCEL -> "Cancel request to $personName?"
        }
        val body = when (pending.action) {
            PendingConfirmAction.ACCEPT -> "You and $personName will become approved connections and can message freely."
            PendingConfirmAction.DECLINE -> "$personName's request will be moved to Done and their pending thread cleared."
            PendingConfirmAction.CANCEL -> "Your pending friend request to $personName will be canceled."
        }
        val inFlight = inFlightIds.contains(pending.item.user.id)
        AlertDialog(
            onDismissRequest = { if (!inFlight) confirmState = null },
            title = { Text(title, fontWeight = FontWeight.Bold) },
            text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                Button(
                    enabled = !inFlight,
                    onClick = {
                        when (pending.action) {
                            PendingConfirmAction.ACCEPT -> onAccept(pending.item.user.id)
                            PendingConfirmAction.DECLINE -> onDecline(pending.item.user.id)
                            PendingConfirmAction.CANCEL -> onCancel(pending.item.user.id)
                        }
                        confirmState = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("requests_confirm_dialog_button")
                ) {
                    Text(
                        when (pending.action) {
                            PendingConfirmAction.ACCEPT -> "Accept"
                            PendingConfirmAction.DECLINE -> "Decline"
                            PendingConfirmAction.CANCEL -> "Cancel request"
                        }
                    )
                }
            },
            dismissButton = {
                OutlinedButton(
                    enabled = !inFlight,
                    onClick = { confirmState = null },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("requests_confirm_dismiss_button")
                ) { Text("Keep") }
            }
        )
    }
}

@Composable
private fun RequestItemCard(
    item: FriendRequestCardItem,
    isReceived: Boolean,
    isInFlight: Boolean,
    onOpenPartner: () -> Unit,
    onAcceptClick: () -> Unit,
    onDeclineClick: () -> Unit,
    onCancelClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenPartner)
            .testTag("request_card_${item.user.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(modifier = Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                    if (item.user.avatarUrl.isNotBlank()) {
                        AsyncImage(
                            model = rememberBoundedImageRequest(data = item.user.avatarUrl, width = 48.dp),
                            contentDescription = item.user.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape)
                        )
                    } else {
                        Text(item.user.name.take(1).uppercase(), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(item.user.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "@${item.user.handle.removePrefix("@")} • ${RequestTimeFormatter.formatRelativeTime(item.timestampMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val pillColor = when (item.outcome) {
                    RequestOutcome.PENDING -> MaterialTheme.colorScheme.tertiaryContainer
                    RequestOutcome.ACCEPTED -> MaterialTheme.colorScheme.primaryContainer
                    RequestOutcome.DECLINED -> MaterialTheme.colorScheme.errorContainer
                    RequestOutcome.CANCELED -> MaterialTheme.colorScheme.surfaceContainerHighest
                }
                Surface(shape = RoundedCornerShape(10.dp), color = pillColor) {
                    Text(
                        text = item.outcome.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            if (item.outcome == RequestOutcome.PENDING) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isReceived) {
                        Button(
                            enabled = !isInFlight,
                            onClick = onAcceptClick,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("request_accept_${item.user.id}")
                        ) { Text(if (isInFlight) "Working..." else "Accept", maxLines = 1) }
                        OutlinedButton(
                            enabled = !isInFlight,
                            onClick = onDeclineClick,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("request_decline_${item.user.id}")
                        ) { Text("Decline", maxLines = 1) }
                    } else {
                        OutlinedButton(
                            enabled = !isInFlight,
                            onClick = onCancelClick,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("request_cancel_${item.user.id}")
                        ) { Text(if (isInFlight) "Canceling..." else "Cancel", maxLines = 1) }
                    }
                }
            }
        }
    }
}

@Composable
private fun RequestPrivacyQuickCard(
    dmPermissions: String,
    ghostMode: Boolean,
    showOnlineStatus: Boolean,
    privacySyncError: String?,
    onSelectPermission: (String) -> Unit,
    onToggleGhostMode: (Boolean) -> Unit,
    onToggleShowOnlineStatus: (Boolean) -> Unit,
    onDismissError: () -> Unit
) {
    val isFriendsOnly = dmPermissions.equals("Approved Connections", ignoreCase = true) ||
        dmPermissions.equals("friends", ignoreCase = true)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().testTag("requests_privacy_card")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Stop receiving messages", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("Only approved friends can message you when this is on", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = isFriendsOnly,
                    onCheckedChange = { checked -> onSelectPermission(if (checked) "Approved Connections" else "Everyone") },
                    modifier = Modifier.testTag("requests_stop_messages_switch")
                )
            }
            Text("Who can message me", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Text("Choose who is allowed to start a new chat with you", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Everyone" to "Everyone", "Approved Connections" to "Friends", "Nobody" to "Nobody").forEach { (value, label) ->
                    val selected = dmPermissions.equals(value, ignoreCase = true)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectPermission(value) }
                            .testTag("requests_perm_chip_${label.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                            Text(label, fontSize = 11.5.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Ghost mode", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("Hide your profile and live presence from discovery", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = ghostMode,
                    onCheckedChange = onToggleGhostMode,
                    modifier = Modifier.testTag("requests_ghost_mode_switch")
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Show online status", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("Let people see when you are active right now", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = showOnlineStatus,
                    onCheckedChange = onToggleShowOnlineStatus,
                    modifier = Modifier.testTag("requests_show_online_switch")
                )
            }
            if (!privacySyncError.isNullOrBlank()) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(privacySyncError, color = MaterialTheme.colorScheme.error, fontSize = 11.5.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismissError, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text("Dismiss") }
                }
            }
        }
    }
}
