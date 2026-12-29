package co.znxdnd.echotalk.ui.screens.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.ui.components.EchoGlassBottomSheet
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.text.SimpleDateFormat
import java.time.Instant
import java.util.Date
import java.util.Locale

enum class ProfileMuteOption(val label: String, val durationMinutes: Int?) {
    ON("On", 0),
    ONE_HOUR("1 hour", 60),
    EIGHT_HOURS("8 hours", 8 * 60),
    UNTIL_TOMORROW("Until tomorrow", 24 * 60),
    FOREVER("Forever", null)
}

object FriendFactsRules {
    const val MAX_PRIVATE_NOTE_CHARS = 200

    fun formatFriendsSince(acceptedAtIso: String?): String? {
        if (acceptedAtIso.isNullOrBlank()) return null
        val millis = runCatching { Instant.parse(acceptedAtIso).toEpochMilli() }.getOrNull() ?: return null
        val label = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(millis))
        return "Friends since $label"
    }

    /** Mutual friends are shown ONLY as a number, and ONLY to friends when N > 0 (Rule 4). */
    fun formatMutualFriendsCount(isFriend: Boolean, count: Int): String? {
        if (!isFriend || count <= 0) return null
        return "Mutual friends: $count"
    }

    fun clampPrivateNote(raw: String): String = raw.take(MAX_PRIVATE_NOTE_CHARS)
}

/** Calls verified RPC `mutual_friend_count(p_other)`. Returns count integer only, never names. */
suspend fun fetchMutualFriendCountRpc(otherUserId: String): Result<Int> = runCatching {
    if (otherUserId.isBlank()) return@runCatching 0
    val client = SupabaseClientProvider.getClientOrNull() ?: return@runCatching 0
    val raw = client.postgrest.rpc(
        "mutual_friend_count",
        buildJsonObject { put("p_other", otherUserId) }
    ).data.trim()
    raw.toIntOrNull() ?: 0
}

/** Writes private note (max 200 chars) to `friend_private_notes` owned by the signed-in user. */
suspend fun saveFriendPrivateNote(userId: String, friendId: String, note: String): Result<Unit> = runCatching {
    if (userId.isBlank() || friendId.isBlank()) return@runCatching
    val client = SupabaseClientProvider.getClientOrNull()
        ?: error("Unable to save note while offline.")
    client.postgrest["friend_private_notes"].upsert(
        buildJsonObject {
            put("user_id", userId)
            put("friend_id", friendId)
            put("note", FriendFactsRules.clampPrivateNote(note.trim()))
        }
    )
}

/** Applies mute preference via verified RPC `chat_set_mute`. */
suspend fun setChatMuteRpc(partnerId: String, option: ProfileMuteOption): Result<Unit> = runCatching {
    if (partnerId.isBlank()) return@runCatching
    val client = SupabaseClientProvider.getClientOrNull()
        ?: error("Unable to update notification settings while offline.")
    client.postgrest.rpc(
        "chat_set_mute",
        buildJsonObject {
            put("p_partner_id", partnerId)
            put("p_minutes", option.durationMinutes ?: -1)
        }
    )
}

/** Displays "Friends since <month year>" and number-only "Mutual friends: N". */
@Composable
fun FriendFactsBar(
    isFriend: Boolean,
    acceptedAtIso: String?,
    mutualCount: Int,
    modifier: Modifier = Modifier
) {
    val since = if (isFriend) FriendFactsRules.formatFriendsSince(acceptedAtIso) else null
    val mutual = FriendFactsRules.formatMutualFriendsCount(isFriend, mutualCount)
    if (since == null && mutual == null) return
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("friend_facts_bar"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (since != null) {
            Text(since, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (mutual != null) {
            Text(mutual, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Glass sheet for editing a private note / nickname (max 200 characters) visible only to you. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivateNoteSheet(
    initialNote: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember(initialNote) { mutableStateOf(FriendFactsRules.clampPrivateNote(initialNote)) }
    EchoGlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).testTag("private_note_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Private note & nickname", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(
                "Only you can see this note.",
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = text,
                onValueChange = { text = FriendFactsRules.clampPrivateNote(it) },
                label = { Text("Note") },
                supportingText = { Text("${text.length}/${FriendFactsRules.MAX_PRIVATE_NOTE_CHARS}") },
                maxLines = 4,
                modifier = Modifier.fillMaxWidth().testTag("private_note_input")
            )
            Button(
                onClick = { onSave(text.trim()); onDismiss() },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("private_note_save_btn")
            ) {
                Text("Save note")
            }
        }
    }
}

/** Mute options sheet matching `chat_set_mute`: On, 1 hour, 8 hours, Until tomorrow, Forever + Sound choice (14.9). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileMuteSheet(
    onSelectOption: (ProfileMuteOption) -> Unit,
    onDismiss: () -> Unit,
    selectedSound: String = "Default",
    onSelectSound: ((String) -> Unit)? = null
) {
    val soundChoices = listOf("Default", "Soft chime", "Gentle pulse", "Silent")
    EchoGlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp).testTag("profile_mute_sheet"),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Notifications", fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 6.dp))
            ProfileMuteOption.entries.forEach { option ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { onSelectOption(option); onDismiss() }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(option.label, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
                }
            }
            if (onSelectSound != null) {
                androidx.compose.material3.HorizontalDivider(
                    thickness = ProfileUiTokens.DividerThickness,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
                Text("Sound", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                soundChoices.forEach { sound ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onSelectSound(sound) }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(sound, fontSize = 14.5.sp, color = MaterialTheme.colorScheme.onSurface)
                        if (sound == selectedSound) {
                            Text("Selected", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Deduplicated action row for someone else's profile:
 * Message (primary), Add friend / Requested / Friends (secondary), More
 * (Block, Report, Copy link, Share, Mute, plus existing Call / Video / Gift / Chat theme / Pin / Archive / Contact / Quiet room / Time capsule).
 */
@Composable
fun ProfileV2ActionRow(
    friendLabel: String,
    onMessage: () -> Unit,
    onFriendAction: () -> Unit,
    onBlock: () -> Unit,
    onReport: () -> Unit,
    onCopyLink: () -> Unit,
    onShare: () -> Unit,
    onMute: () -> Unit,
    onVoiceCall: (() -> Unit)? = null,
    onVideoCall: (() -> Unit)? = null,
    onGift: (() -> Unit)? = null,
    onPrivateNote: (() -> Unit)? = null,
    onChatTheme: (() -> Unit)? = null,
    onPinChat: (() -> Unit)? = null,
    onArchiveChat: (() -> Unit)? = null,
    onSendContactCard: (() -> Unit)? = null,
    onInviteQuietRoom: (() -> Unit)? = null,
    onSendTimeCapsule: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("profile_v2_action_row"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Button(onClick = onMessage, modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("profile_v2_message_btn")) {
            Text("Message", fontWeight = FontWeight.SemiBold)
        }
        OutlinedButton(onClick = onFriendAction, modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("profile_v2_friend_btn")) {
            Text(friendLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box {
            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(48.dp).testTag("profile_v2_more_btn")) {
                Icon(Icons.Default.MoreHoriz, contentDescription = "More actions")
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                if (onVoiceCall != null) DropdownMenuItem(text = { Text("Voice call") }, onClick = { menuOpen = false; onVoiceCall() })
                if (onVideoCall != null) DropdownMenuItem(text = { Text("Video call") }, onClick = { menuOpen = false; onVideoCall() })
                if (onPrivateNote != null) DropdownMenuItem(text = { Text("Private note") }, onClick = { menuOpen = false; onPrivateNote() })
                if (onGift != null) DropdownMenuItem(text = { Text("Gift") }, onClick = { menuOpen = false; onGift() })
                if (onChatTheme != null) DropdownMenuItem(text = { Text("Chat theme for this chat") }, onClick = { menuOpen = false; onChatTheme() })
                if (onPinChat != null) DropdownMenuItem(text = { Text("Pin chat") }, onClick = { menuOpen = false; onPinChat() })
                if (onArchiveChat != null) DropdownMenuItem(text = { Text("Archive chat") }, onClick = { menuOpen = false; onArchiveChat() })
                if (onSendContactCard != null) DropdownMenuItem(text = { Text("Send contact card") }, onClick = { menuOpen = false; onSendContactCard() })
                if (onInviteQuietRoom != null) DropdownMenuItem(text = { Text("Invite to a quiet room") }, onClick = { menuOpen = false; onInviteQuietRoom() })
                if (onSendTimeCapsule != null) DropdownMenuItem(text = { Text("Send a time capsule") }, onClick = { menuOpen = false; onSendTimeCapsule() })
                DropdownMenuItem(text = { Text("Share") }, onClick = { menuOpen = false; onShare() })
                DropdownMenuItem(text = { Text("Copy link") }, onClick = { menuOpen = false; onCopyLink() })
                DropdownMenuItem(text = { Text("Mute") }, onClick = { menuOpen = false; onMute() })
                DropdownMenuItem(text = { Text("Report") }, onClick = { menuOpen = false; onReport() })
                DropdownMenuItem(text = { Text("Block") }, onClick = { menuOpen = false; onBlock() })
            }
        }
    }
}
