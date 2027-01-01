package co.znxdnd.echotalk.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.User

/**
 * Bottom sheet showing who reacted to a message with a given emoji (or all reactions).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhoReactedSheet(
    message: ChatMessage,
    selectedEmoji: String?,
    usersByKey: Map<String, User>,
    currentUser: User,
    onDismiss: () -> Unit
) {
    val entries = buildList {
        val targetMap = if (!selectedEmoji.isNullOrBlank()) {
            mapOf(selectedEmoji to message.userReactions[selectedEmoji].orEmpty())
        } else {
            message.userReactions
        }
        targetMap.forEach { (emoji, reactors) ->
            reactors.forEach { reactorKey ->
                val resolved = usersByKey[reactorKey]
                    ?: if (reactorKey == currentUser.id || reactorKey.equals(currentUser.name, ignoreCase = true)) {
                        currentUser
                    } else null
                add(Triple(emoji, reactorKey, resolved))
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = Modifier.testTag("who_reacted_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (!selectedEmoji.isNullOrBlank()) "Reactions  $selectedEmoji" else "Reactions",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            if (entries.isEmpty()) {
                Text(
                    text = "No reactions yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 280.dp)
                ) {
                    items(entries, key = { "${it.first}_${it.second}" }) { (emoji, key, user) ->
                        val displayName = when {
                            user != null && user.id == currentUser.id -> "You"
                            user != null -> user.name
                            else -> key
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("who_reacted_row_${key}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                UserAvatar(
                                    displayName = user?.name ?: key,
                                    avatarUrl = user?.avatarUrl.orEmpty(),
                                    userId = user?.id ?: key,
                                    size = 38.dp,
                                    contentDescription = "$displayName avatar"
                                )
                                Column {
                                    Text(
                                        text = displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    val handle = user?.handle.orEmpty()
                                    if (handle.isNotBlank()) {
                                        Text(
                                            text = "@${handle.removePrefix("@")}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            Text(text = emoji, fontSize = 22.sp)
                        }
                    }
                }
            }
        }
    }
}
