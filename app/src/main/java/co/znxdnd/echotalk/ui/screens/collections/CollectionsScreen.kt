package co.znxdnd.echotalk.ui.screens.collections

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.collections.CollectionRules
import co.znxdnd.echotalk.data.collections.CollectionSummary
import co.znxdnd.echotalk.data.collections.CollectionsRepository
import co.znxdnd.echotalk.ui.components.actions.ActionSheet
import co.znxdnd.echotalk.ui.components.actions.ActionSheetItem
import co.znxdnd.echotalk.ui.components.showUndoWithCommit
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun CollectionsScreen(
    onBack: () -> Unit,
    onOpenCollection: (CollectionSummary) -> Unit
) {
    val repo = remember { CollectionsRepository.getInstance() }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var collections by remember { mutableStateOf<List<CollectionSummary>>(emptyList()) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<CollectionSummary?>(null) }
    var menuTarget by remember { mutableStateOf<CollectionSummary?>(null) }

    suspend fun load() {
        loading = true
        errorText = null
        val res = repo.collectionsList()
        loading = false
        res.onSuccess { collections = it }
            .onFailure { errorText = it.message ?: "Could not load collections." }
    }

    LaunchedEffect(Unit) {
        load()
    }

    fun deleteWithUndo(col: CollectionSummary) {
        val previous = collections
        collections = collections.filterNot { it.id == col.id }
        scope.launch {
            showUndoWithCommit(
                hostState = snackbarHostState,
                message = "Deleted ${col.name}",
                onRestore = { collections = previous },
                onCommit = { repo.collectionDelete(col.id).getOrThrow() },
                onError = { err -> scope.launch { snackbarHostState.showSnackbar(err) } }
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Saved") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                modifier = Modifier.testTag("collections_create_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "New collection")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Text(
                text = "Only you can see these collections.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            when {
                loading && collections.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                errorText != null && collections.isEmpty() -> {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = errorText.orEmpty(),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { scope.launch { load() } },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Retry")
                            }
                        }
                    }
                }
                else -> {
                    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                        isRefreshing = loading,
                        onRefresh = { scope.launch { load() } },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("collections_pull_refresh")
                    ) {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(collections, key = { it.id }) { col ->
                            val isFav = col.name.equals("Favourites", ignoreCase = true)
                            var visible by remember(col.id) { mutableStateOf(false) }
                            LaunchedEffect(col.id) { visible = true }

                            androidx.compose.animation.AnimatedVisibility(
                                visible = visible,
                                enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 6 }
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(20.dp))
                                        .combinedClickable(
                                            onClick = { onOpenCollection(col) },
                                            onLongClick = { if (!isFav) menuTarget = col }
                                        )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (isFav) Icons.Filled.Favorite else Icons.Filled.Bookmark,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = col.name,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "${col.itemCount} items",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (!isFav) {
                                            IconButton(onClick = { menuTarget = col }) {
                                                Icon(
                                                    imageVector = Icons.Filled.MoreVert,
                                                    contentDescription = "Collection actions"
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    }
                }
            }
        }
    }

    menuTarget?.let { target ->
        ActionSheet(
            title = target.name,
            items = listOf(
                ActionSheetItem(
                    label = "Rename",
                    icon = Icons.Filled.Edit,
                    onClick = { renameTarget = target }
                ),
                ActionSheetItem(
                    label = "Delete collection",
                    icon = Icons.Filled.Delete,
                    isDestructive = true,
                    onClick = { deleteWithUndo(target) }
                )
            ),
            onDismiss = { menuTarget = null }
        )
    }

    if (showCreateDialog) {
        CollectionNameDialog(
            title = "New collection",
            initialName = "",
            confirmLabel = "Create",
            onDismiss = { showCreateDialog = false },
            onConfirm = { name ->
                scope.launch {
                    repo.collectionCreate(name, true).onSuccess {
                        showCreateDialog = false
                        load()
                    }.onFailure { err ->
                        snackbarHostState.showSnackbar(err.message ?: "Could not create collection.")
                    }
                }
            }
        )
    }

    renameTarget?.let { target ->
        CollectionNameDialog(
            title = "Rename collection",
            initialName = target.name,
            confirmLabel = "Save",
            onDismiss = { renameTarget = null },
            onConfirm = { name ->
                scope.launch {
                    repo.collectionRename(target.id, name).onSuccess {
                        renameTarget = null
                        load()
                    }.onFailure { err ->
                        snackbarHostState.showSnackbar(err.message ?: "Could not rename collection.")
                    }
                }
            }
        )
    }
}

@Composable
private fun CollectionNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= CollectionRules.MAX_NAME_LENGTH) name = it },
                label = { Text("Collection name") },
                singleLine = true,
                supportingText = { Text("${name.length}/${CollectionRules.MAX_NAME_LENGTH}") },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name) },
                enabled = CollectionRules.isValidName(name),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}
