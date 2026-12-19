package co.znxdnd.echotalk.ui.components.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import co.znxdnd.echotalk.data.discover.DiscoverHiddenPerson
import co.znxdnd.echotalk.data.discover.DiscoverRepository
import co.znxdnd.echotalk.data.discover.DiscoverRules
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverHiddenListSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val repository = remember { DiscoverRepository.getInstance() }

    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var hiddenList by remember { mutableStateOf<List<DiscoverHiddenPerson>>(emptyList()) }

    // Map of userId to pending unhide Job & person
    val pendingUnhides = remember { mutableStateMapOf<String, Pair<DiscoverHiddenPerson, Job>>() }
    var lastUnhiddenPerson by remember { mutableStateOf<DiscoverHiddenPerson?>(null) }
    var undoSecondsRemaining by remember { mutableIntStateOf(0) }

    fun commitUnhide(userId: String) {
        val entry = pendingUnhides.remove(userId)
        entry?.second?.cancel()
        coroutineScope.launch {
            repository.unhide(userId)
        }
        if (lastUnhiddenPerson?.userId == userId) {
            lastUnhiddenPerson = null
            undoSecondsRemaining = 0
        }
    }

    fun commitAllPending() {
        val copy = pendingUnhides.toMap()
        pendingUnhides.clear()
        coroutineScope.launch {
            copy.forEach { (userId, pair) ->
                pair.second.cancel()
                repository.unhide(userId)
            }
        }
    }

    LaunchedEffect(Unit) {
        isLoading = true
        errorMessage = null
        repository.hiddenList()
            .onSuccess { list ->
                hiddenList = list
                isLoading = false
            }
            .onFailure { err ->
                errorMessage = err.message ?: "Could not load hidden people."
                isLoading = false
            }
    }

    ModalBottomSheet(
        onDismissRequest = {
            commitAllPending()
            onDismiss()
        },
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = modifier.testTag("discover_hidden_list_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp, top = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Hidden from Discover",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("discover_hidden_sheet_title")
                )
                IconButton(
                    onClick = {
                        commitAllPending()
                        onDismiss()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("discover_hidden_sheet_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close hidden people sheet"
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Undo Banner if an item was unhidden within the 5-second window
            if (lastUnhiddenPerson != null && undoSecondsRemaining > 0) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.inverseSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .testTag("discover_unhide_undo_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Unhiding ${lastUnhiddenPerson?.name} (${undoSecondsRemaining}s)",
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        TextButton(
                            onClick = {
                                val person = lastUnhiddenPerson
                                if (person != null) {
                                    val entry = pendingUnhides.remove(person.userId)
                                    entry?.second?.cancel()
                                    hiddenList = listOf(person) + hiddenList
                                    lastUnhiddenPerson = null
                                    undoSecondsRemaining = 0
                                }
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("discover_unhide_undo_btn")
                        ) {
                            Text(
                                text = "Undo",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.inversePrimary
                            )
                        }
                    }
                }
            }

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.testTag("discover_hidden_loading"))
                }
            } else if (errorMessage != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = errorMessage ?: "Error",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedButton(
                        onClick = {
                            coroutineScope.launch {
                                isLoading = true
                                errorMessage = null
                                repository.hiddenList()
                                    .onSuccess { list ->
                                        hiddenList = list
                                        isLoading = false
                                    }
                                    .onFailure { err ->
                                        errorMessage = err.message ?: "Could not load hidden people."
                                        isLoading = false
                                    }
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Retry")
                    }
                }
            } else if (hiddenList.isEmpty() && pendingUnhides.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No one is hidden from Discover.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.testTag("discover_hidden_empty")
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .testTag("discover_hidden_list"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(hiddenList, key = { it.userId }) { person ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("discover_hidden_row_${person.userId}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surface),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (person.avatarUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = person.avatarUrl,
                                                contentDescription = "Avatar of ${person.name}",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Default.Person,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = person.name.ifBlank { "User" },
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                TextButton(
                                    onClick = {
                                        // Remove immediately from UI
                                        hiddenList = hiddenList.filterNot { it.userId == person.userId }
                                        lastUnhiddenPerson = person
                                        undoSecondsRemaining = DiscoverRules.UNDO_WINDOW_SECONDS

                                        val job = coroutineScope.launch {
                                            for (s in DiscoverRules.UNDO_WINDOW_SECONDS downTo 1) {
                                                undoSecondsRemaining = s
                                                delay(1000L)
                                            }
                                            commitUnhide(person.userId)
                                        }
                                        pendingUnhides[person.userId] = Pair(person, job)
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("discover_unhide_btn_${person.userId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Visibility,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Unhide", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
