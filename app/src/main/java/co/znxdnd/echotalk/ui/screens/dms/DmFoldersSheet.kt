package co.znxdnd.echotalk.ui.screens.dms

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import co.znxdnd.echotalk.data.folders.DmFolder
import co.znxdnd.echotalk.data.folders.DmFoldersLogic
import co.znxdnd.echotalk.data.folders.FolderMutationResult
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DmFolderEditorSheet(
    editingFolder: DmFolder?,
    availablePartners: List<User>,
    folderCount: Int,
    folderLimit: Int,
    onSaveCreate: (name: String, memberIds: Set<String>) -> FolderMutationResult,
    onSaveRenameAndMembers: (folderId: String, name: String, memberIds: Set<String>) -> FolderMutationResult,
    onDeleteFolder: (folderId: String) -> Unit,
    onLimitReached: (currentLimit: Int, premiumLimit: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var folderName by remember(editingFolder?.id) { mutableStateOf(editingFolder?.name.orEmpty()) }
    var selectedIds by remember(editingFolder?.id) { mutableStateOf(editingFolder?.memberPartnerIds ?: emptySet()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG),
        modifier = Modifier.testTag("dm_folder_editor_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (editingFolder == null) Icons.Default.Folder else Icons.Default.FolderOpen,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (editingFolder == null) "New folder" else "Edit folder",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "$folderCount/$folderLimit",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedTextField(
                value = folderName,
                onValueChange = {
                    if (it.length <= DmFoldersLogic.MAX_FOLDER_NAME_LENGTH) {
                        folderName = it
                        errorMessage = null
                    }
                },
                label = { Text("Folder name") },
                placeholder = { Text("Work, Family, Study...") },
                singleLine = true,
                isError = errorMessage != null,
                supportingText = {
                    Text(
                        errorMessage ?: "${folderName.trim().length}/${DmFoldersLogic.MAX_FOLDER_NAME_LENGTH}"
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dm_folder_name_input")
            )

            Text(
                text = "Included chats (${selectedIds.size})",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )

            if (availablePartners.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Start a chat to add friends into this folder.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(availablePartners, key = { it.id }) { partner ->
                        val checked = selectedIds.contains(partner.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable {
                                    selectedIds = if (checked) selectedIds - partner.id else selectedIds + partner.id
                                }
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                                .testTag("dm_folder_member_${partner.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selectedIds = if (isChecked) selectedIds + partner.id else selectedIds - partner.id
                                }
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = partner.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (partner.handle.isNotBlank()) {
                                    Text(
                                        text = "@${partner.handle.removePrefix("@")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (editingFolder != null) {
                    TextButton(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("dm_folder_delete_button")
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Delete")
                    }
                }
                Spacer(Modifier.weight(1f))
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val result = if (editingFolder == null) {
                            onSaveCreate(folderName, selectedIds)
                        } else {
                            onSaveRenameAndMembers(editingFolder.id, folderName, selectedIds)
                        }
                        when (result) {
                            is FolderMutationResult.Success -> onDismiss()
                            is FolderMutationResult.ValidationError -> errorMessage = result.message
                            is FolderMutationResult.LimitReached -> {
                                onDismiss()
                                onLimitReached(result.currentLimit, result.premiumLimit)
                            }
                        }
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("dm_folder_save_button")
                ) {
                    Text(if (editingFolder == null) "Create" else "Save")
                }
            }
        }
    }

    if (showDeleteConfirm && editingFolder != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete \"${editingFolder.name}\"?") },
            text = { Text("This only removes the folder tab. Your conversations stay safe in All Chats.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteFolder(editingFolder.id)
                        onDismiss()
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteConfirm = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
internal fun AssignChatToFoldersDialog(
    partner: User,
    folders: List<DmFolder>,
    onSave: (Set<String>) -> Unit,
    onCreateNewFolder: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedFolderIds by remember(partner.id, folders) {
        mutableStateOf(DmFoldersLogic.folderIdsForPartner(folders, partner.id))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("dm_assign_folders_dialog"),
        title = { Text("Folders for ${partner.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (folders.isEmpty()) {
                    Text(
                        text = "No custom folders yet. Create one to organize your chats.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    folders.forEach { folder ->
                        val checked = selectedFolderIds.contains(folder.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable {
                                    selectedFolderIds = if (checked) selectedFolderIds - folder.id else selectedFolderIds + folder.id
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selectedFolderIds = if (isChecked) selectedFolderIds + folder.id else selectedFolderIds - folder.id
                                }
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = folder.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${folder.memberPartnerIds.size}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                TextButton(
                    onClick = {
                        onDismiss()
                        onCreateNewFolder()
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New folder")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(selectedFolderIds)
                    onDismiss()
                },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Save")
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
