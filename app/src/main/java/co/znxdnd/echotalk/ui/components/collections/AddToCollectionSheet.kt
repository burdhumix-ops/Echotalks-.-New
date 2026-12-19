package co.znxdnd.echotalk.ui.components.collections

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.collections.CollectionRules
import co.znxdnd.echotalk.data.collections.CollectionSummary
import co.znxdnd.echotalk.data.collections.CollectionsRepository
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToCollectionSheet(
    kind: String,
    refId: String,
    itemTitle: String? = null,
    onDismiss: () -> Unit,
    onChanged: (Boolean) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val repo = remember { CollectionsRepository.getInstance() }
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var collections by remember { mutableStateOf<List<CollectionSummary>>(emptyList()) }
    var memberCollectionIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var noteText by remember { mutableStateOf("") }
    var showCreateField by remember { mutableStateOf(false) }
    var newCollectionName by remember { mutableStateOf("") }
    var busyId by remember { mutableStateOf<String?>(null) }

    suspend fun loadAll() {
        loading = true
        errorText = null
        val listRes = repo.collectionsList()
        if (listRes.isFailure) {
            loading = false
            errorText = listRes.exceptionOrNull()?.message ?: "Could not load collections."
            return
        }
        val list = listRes.getOrDefault(emptyList())
        val presentIn = mutableSetOf<String>()
        list.forEach { col ->
            val items = repo.collectionItemsList(col.id, limit = 500).getOrDefault(emptyList())
            if (items.any { it.kind == kind && it.refId == refId }) {
                presentIn.add(col.id)
            }
        }
        collections = list
        memberCollectionIds = presentIn
        loading = false
    }

    LaunchedEffect(kind, refId) {
        loadAll()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (!itemTitle.isNullOrBlank()) "Save \"$itemTitle\"" else "Save to collection",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            OutlinedTextField(
                value = noteText,
                onValueChange = { if (it.length <= CollectionRules.MAX_NOTE_LENGTH) noteText = it },
                label = { Text("Note (optional)") },
                singleLine = true,
                supportingText = {
                    Text("${noteText.length}/${CollectionRules.MAX_NOTE_LENGTH}")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("collection_note_field")
            )

            if (loading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (errorText != null) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = errorText.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { scope.launch { loadAll() } },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Retry")
                        }
                    }
                }
            } else {
                collections.forEachIndexed { idx, col ->
                    val isFav = idx == 0 && col.name.equals("Favourites", ignoreCase = true)
                    val isMember = col.id in memberCollectionIds
                    val isBusy = busyId == col.id

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (isMember) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(enabled = busyId == null) {
                                scope.launch {
                                    busyId = col.id
                                    errorText = null
                                    val result = if (isMember) {
                                        repo.collectionRemoveItem(col.id, kind, refId)
                                    } else {
                                        repo.collectionAddItem(col.id, kind, refId, noteText)
                                    }
                                    busyId = null
                                    result.onSuccess {
                                        val nextSet = if (isMember) {
                                            memberCollectionIds - col.id
                                        } else {
                                            memberCollectionIds + col.id
                                        }
                                        memberCollectionIds = nextSet
                                        collections = collections.map {
                                            if (it.id == col.id) {
                                                val delta = if (isMember) -1 else 1
                                                it.copy(itemCount = (it.itemCount + delta).coerceAtLeast(0))
                                            } else it
                                        }
                                        onChanged(nextSet.isNotEmpty())
                                    }.onFailure { err ->
                                        errorText = err.message ?: "Could not update collection."
                                    }
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isFav) Icons.Filled.Favorite else Icons.Filled.Bookmark,
                                    contentDescription = null,
                                    tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = col.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${col.itemCount} items",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            } else if (isMember) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Saved in ${col.name}",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                if (!showCreateField) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { showCreateField = true }
                            .testTag("new_collection_row")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "New collection",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = newCollectionName,
                                onValueChange = {
                                    if (it.length <= CollectionRules.MAX_NAME_LENGTH) newCollectionName = it
                                },
                                label = { Text("Collection name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                TextButton(
                                    onClick = { showCreateField = false; newCollectionName = "" },
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text("Cancel")
                                }
                                Button(
                                    onClick = {
                                        scope.launch {
                                            val clean = newCollectionName.trim()
                                            if (!CollectionRules.isValidName(clean)) return@launch
                                            val createRes = repo.collectionCreate(clean, true)
                                            createRes.onSuccess { newId ->
                                                repo.collectionAddItem(newId, kind, refId, noteText)
                                                newCollectionName = ""
                                                showCreateField = false
                                                onChanged(true)
                                                loadAll()
                                            }.onFailure { err ->
                                                errorText = err.message ?: "Could not create collection."
                                            }
                                        }
                                    },
                                    enabled = CollectionRules.isValidName(newCollectionName),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text("Create & save")
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
