package co.znxdnd.echotalk.ui.screens.storage

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.data.repository.StorageRepository
import co.znxdnd.echotalk.data.stories.DriveError
import co.znxdnd.echotalk.data.stories.DriveResult
import co.znxdnd.echotalk.data.stories.DriveService
import co.znxdnd.echotalk.data.stories.StorageItem
import co.znxdnd.echotalk.data.stories.StorageReport
import co.znxdnd.echotalk.data.stories.StorageRules
import co.znxdnd.echotalk.data.stories.StorageStatus
import co.znxdnd.echotalk.ui.components.LocalFloatingBottomBarClearance
import co.znxdnd.echotalk.ui.screens.settings.SettingsCardShape
import co.znxdnd.echotalk.ui.screens.settings.SettingsGroupCard
import co.znxdnd.echotalk.ui.screens.settings.settingsGroupBorder
import co.znxdnd.echotalk.ui.screens.settings.settingsGroupSurfaceColor
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.activeSpecialTextPrimary
import co.znxdnd.echotalk.ui.theme.activeSpecialTextSecondary
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.launch

@Composable
fun ManageStorageScreen(
    posterId: String? = null,
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val scope = rememberCoroutineScope()

    val resolvedPosterId = remember(posterId) {
        posterId?.takeIf { it.isNotBlank() }
            ?: runCatching { SupabaseClientProvider.getClientOrNull()?.auth?.currentUserOrNull()?.id }.getOrNull().orEmpty()
    }

    val authManager = remember(context) { co.znxdnd.echotalk.auth.FirebaseAuthManager.getInstance(context) }
    val signedInEmail = remember { authManager.takeIf { it.isGoogleAccountSession() }?.userEmail?.value }
    var driveAccountEmail by remember {
        mutableStateOf(DriveService.getConnectedEmail(context))
    }

    var isConnected by remember { mutableStateOf(DriveService.isConnected(context)) }
    var activeToken by remember { mutableStateOf<String?>(null) }
    var report by remember { mutableStateOf<StorageReport?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var isWorking by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    var chooseItemsMode by remember { mutableStateOf(false) }
    var selectedFileIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    var showFreeUpConfirm by remember { mutableStateOf(false) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }
    var itemToDelete by remember { mutableStateOf<StorageItem?>(null) }
    var showDisconnectConfirm by remember { mutableStateOf(false) }

    suspend fun loadWithToken(token: String) {
        if (resolvedPosterId.isBlank()) {
            errorMessage = "Please sign in to inspect story storage."
            return
        }
        isLoading = true
        errorMessage = null
        when (val res = StorageRepository.buildStorageReport(resolvedPosterId, token)) {
            is DriveResult.Ok -> {
                report = res.value
                selectedFileIds = emptySet()
            }
            is DriveResult.Err -> {
                errorMessage = co.znxdnd.echotalk.data.storage.DriveAccountAndErrorHelper
                    .friendlyMessageForDriveError(res.error)
            }
        }
        isLoading = false
    }

    val consentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && activity != null) {
            scope.launch {
                when (val auth = DriveService.authorize(activity)) {
                    is DriveService.Auth.Token -> {
                        DriveService.setConnected(context, true)
                        DriveService.setConsentSeen(context)
                        isConnected = true
                        activeToken = auth.value
                        loadWithToken(auth.value)
                    }
                    else -> {
                        errorMessage = "Google Drive permission was not granted."
                    }
                }
            }
        }
    }

    fun refreshStorage(accountHint: String? = signedInEmail) {
        val act = activity ?: return
        scope.launch {
            isLoading = true
            errorMessage = null
            when (val auth = DriveService.authorize(act, accountHint)) {
                is DriveService.Auth.Token -> {
                    DriveService.setConnected(context, true)
                    driveAccountEmail = DriveService.getConnectedEmail(context)
                    isConnected = true
                    activeToken = auth.value
                    loadWithToken(auth.value)
                }
                is DriveService.Auth.NeedsConsent -> {
                    isLoading = false
                    consentLauncher.launch(IntentSenderRequest.Builder(auth.intent).build())
                }
                is DriveService.Auth.Failed -> {
                    isLoading = false
                    errorMessage = "Connect Google Drive to view and manage your story files."
                }
            }
        }
    }

    LaunchedEffect(isConnected, resolvedPosterId) {
        if (isConnected && activity != null && resolvedPosterId.isNotBlank()) {
            refreshStorage()
        }
    }

    if (showFreeUpConfirm) {
        val currentReport = report
        val unusedFiles = currentReport?.items?.filter { it.status == StorageStatus.UNUSED }.orEmpty()
        AlertDialog(
            onDismissRequest = { if (!isWorking) showFreeUpConfirm = false },
            containerColor = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG),
            icon = { Icon(Icons.Default.CleaningServices, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Free up space?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Remove ${unusedFiles.size} unused file(s) (${StorageRules.formatBytes(currentReport?.unusedBytes ?: 0L)}) from Google Drive? Live and saved stories won't be affected."
                )
            },
            confirmButton = {
                Button(
                    enabled = !isWorking,
                    onClick = {
                        val token = activeToken ?: return@Button
                        val ids = unusedFiles.map { it.driveFileId }
                        scope.launch {
                            isWorking = true
                            val deleted = StorageRepository.deleteDriveFiles(token, ids)
                            isWorking = false
                            showFreeUpConfirm = false
                            statusMessage = "Removed $deleted unused file(s)."
                            loadWithToken(token)
                        }
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("confirm_free_up_space_button")
                ) {
                    Text("Free up space")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isWorking,
                    onClick = { showFreeUpConfirm = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showBulkDeleteConfirm) {
        val selectedItems = report?.items?.filter { selectedFileIds.contains(it.driveFileId) }.orEmpty()
        val includesProtected = selectedItems.any { it.status == StorageStatus.SAVED || it.status == StorageStatus.LIVE }
        AlertDialog(
            onDismissRequest = { if (!isWorking) showBulkDeleteConfirm = false },
            containerColor = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG),
            icon = { Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Delete ${selectedItems.size} selected item(s)?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (includesProtected) {
                        "Your selection includes live or saved stories. Deleting their Google Drive files will make those stories unavailable."
                    } else {
                        "These files will be permanently deleted from your EchoTalks Stories folder in Google Drive."
                    }
                )
            },
            confirmButton = {
                Button(
                    enabled = !isWorking,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        val token = activeToken ?: return@Button
                        val ids = selectedItems.map { it.driveFileId }
                        scope.launch {
                            isWorking = true
                            val deleted = StorageRepository.deleteDriveFiles(token, ids)
                            isWorking = false
                            showBulkDeleteConfirm = false
                            chooseItemsMode = false
                            selectedFileIds = emptySet()
                            statusMessage = "Deleted $deleted file(s) from Google Drive."
                            loadWithToken(token)
                        }
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("confirm_bulk_delete_storage_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isWorking,
                    onClick = { showBulkDeleteConfirm = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    itemToDelete?.let { item ->
        val isActiveOrSaved = item.status == StorageStatus.SAVED || item.status == StorageStatus.LIVE
        AlertDialog(
            onDismissRequest = { if (!isWorking) itemToDelete = null },
            containerColor = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG),
            icon = { Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Delete file from Drive?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (isActiveOrSaved) {
                        "\"${item.name}\" (${StorageRules.formatBytes(item.sizeBytes)}) is currently a ${item.status.label.lowercase()}. Deleting it from Google Drive will make it unavailable."
                    } else {
                        "Delete \"${item.name}\" (${StorageRules.formatBytes(item.sizeBytes)}) permanently from your Google Drive?"
                    }
                )
            },
            confirmButton = {
                Button(
                    enabled = !isWorking,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        val token = activeToken ?: return@Button
                        scope.launch {
                            isWorking = true
                            val deleted = StorageRepository.deleteDriveFiles(token, listOf(item.driveFileId))
                            isWorking = false
                            itemToDelete = null
                            statusMessage = if (deleted > 0) "File removed from Google Drive." else "Couldn't remove file."
                            loadWithToken(token)
                        }
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("confirm_delete_single_storage_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isWorking,
                    onClick = { itemToDelete = null },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showDisconnectConfirm) {
        AlertDialog(
            onDismissRequest = { if (!isWorking) showDisconnectConfirm = false },
            containerColor = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG),
            icon = { Icon(Icons.Default.LinkOff, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Disconnect Google Drive?", fontWeight = FontWeight.Bold) },
            text = {
                Text("EchoTalks will stop accessing your Google Drive until you connect it again. Existing files stay in your Drive.")
            },
            confirmButton = {
                Button(
                    enabled = !isWorking,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        scope.launch {
                            isWorking = true
                            val token = activeToken.orEmpty()
                            if (token.isNotBlank()) {
                                StorageRepository.disconnectDrive(context, token)
                            } else {
                                DriveService.setConnected(context, false)
                            }
                            isWorking = false
                            showDisconnectConfirm = false
                            isConnected = false
                            activeToken = null
                            report = null
                            chooseItemsMode = false
                            selectedFileIds = emptySet()
                            statusMessage = "Google Drive disconnected."
                            onBack()
                        }
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("confirm_disconnect_drive_button")
                ) {
                    Text("Disconnect")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isWorking,
                    onClick = { showDisconnectConfirm = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    val floatingBottomClearance = LocalFloatingBottomBarClearance.current
    val primaryInk = activeSpecialTextPrimary()
    val secondaryInk = activeSpecialTextSecondary()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("manage_storage_screen"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = floatingBottomClearance + 20.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!isConnected) {
            item {
                SettingsGroupCard(tint = AuroraGlassTint.BLUE) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "Google Drive is not connected",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryInk
                        )
                        Text(
                            text = "Connect Google Drive to view stories saved in your EchoTalks Stories folder and free up space.",
                            fontSize = 13.sp,
                            color = secondaryInk
                        )
                        Button(
                            onClick = { refreshStorage() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("connect_drive_storage_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Connect Google Drive", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            item {
                val currentReport = report
                SettingsGroupCard(tint = AuroraGlassTint.BLUE) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Storage,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Column {
                                    Text(
                                        text = "EchoTalks Stories",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (currentReport != null) {
                                            "${StorageRules.formatBytes(currentReport.totalBytes)} across ${currentReport.items.size} file(s)"
                                        } else {
                                            "Scanning Google Drive..."
                                        },
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = { refreshStorage() },
                                enabled = !isLoading && !isWorking,
                                modifier = Modifier.size(48.dp).testTag("refresh_storage_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh storage")
                            }
                        }

                        if (currentReport != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StorageBreakdownPill(
                                    label = "Saved",
                                    count = currentReport.savedCount,
                                    sizeText = StorageRules.formatBytes(currentReport.savedBytes),
                                    accent = Color(0xFF10B981),
                                    modifier = Modifier.weight(1f)
                                )
                                StorageBreakdownPill(
                                    label = "Live",
                                    count = currentReport.liveCount,
                                    sizeText = StorageRules.formatBytes(currentReport.liveBytes),
                                    accent = Color(0xFF3B82F6),
                                    modifier = Modifier.weight(1f)
                                )
                                StorageBreakdownPill(
                                    label = "Unused",
                                    count = currentReport.unusedCount,
                                    sizeText = StorageRules.formatBytes(currentReport.unusedBytes),
                                    accent = Color(0xFFF59E0B),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { showFreeUpConfirm = true },
                                    enabled = currentReport.unusedCount > 0 && !isWorking && !isLoading,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("free_up_space_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Free up space", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }

                                OutlinedButton(
                                    onClick = {
                                        chooseItemsMode = !chooseItemsMode
                                        if (!chooseItemsMode) selectedFileIds = emptySet()
                                    },
                                    enabled = currentReport.items.isNotEmpty() && !isWorking && !isLoading,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("choose_storage_items_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(
                                        text = if (chooseItemsMode) "Done" else "Choose items",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (chooseItemsMode && selectedFileIds.isNotEmpty()) {
                                Button(
                                    onClick = { showBulkDeleteConfirm = true },
                                    enabled = !isWorking,
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("delete_selected_storage_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Delete selected (${selectedFileIds.size})", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        if (co.znxdnd.echotalk.data.storage.DriveAccountAndErrorHelper.accountsMismatch(signedInEmail, driveAccountEmail)) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("manage_storage_account_mismatch_banner")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Google Drive is connected to $driveAccountEmail instead of $signedInEmail.",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                val token = activeToken.orEmpty()
                                                if (token.isNotBlank()) {
                                                    StorageRepository.disconnectDrive(context, token)
                                                } else {
                                                    DriveService.setConnected(context, false)
                                                }
                                                activeToken = null
                                                driveAccountEmail = null
                                                refreshStorage(accountHint = signedInEmail)
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("manage_storage_switch_account_button"),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("Switch to $signedInEmail", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            statusMessage?.let { msg ->
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = msg,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            errorMessage?.let { err ->
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            if (isLoading) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            } else {
                val itemsList = report?.items.orEmpty()
                if (itemsList.isEmpty() && errorMessage == null) {
                    item {
                        SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FolderOpen,
                                    contentDescription = null,
                                    tint = secondaryInk,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "No story files in Google Drive",
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = primaryInk
                                )
                                Text(
                                    text = "Stories you post or save to your profile will appear here.",
                                    fontSize = 12.sp,
                                    color = secondaryInk
                                )
                            }
                        }
                    }
                } else {
                    items(itemsList, key = { it.driveFileId }) { item ->
                        val isSelected = selectedFileIds.contains(item.driveFileId)
                        StorageFileRow(
                            item = item,
                            chooseMode = chooseItemsMode,
                            selected = isSelected,
                            onToggleSelect = {
                                selectedFileIds = if (isSelected) {
                                    selectedFileIds - item.driveFileId
                                } else {
                                    selectedFileIds + item.driveFileId
                                }
                            },
                            onDeleteClick = { itemToDelete = item }
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = { showDisconnectConfirm = true },
                    enabled = !isWorking,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    border = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("disconnect_drive_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Disconnect Google Drive", fontWeight = FontWeight.SemiBold)
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun StorageBreakdownPill(
    label: String,
    count: Int,
    sizeText: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.14f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Text(
                text = sizeText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "$count file(s)",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StorageFileRow(
    item: StorageItem,
    chooseMode: Boolean,
    selected: Boolean,
    onToggleSelect: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val badgeColor = when (item.status) {
        StorageStatus.SAVED -> Color(0xFF10B981)
        StorageStatus.LIVE -> Color(0xFF3B82F6)
        StorageStatus.UNUSED -> Color(0xFFF59E0B)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SettingsCardShape)
            .then(
                if (chooseMode) Modifier.clickable(onClick = onToggleSelect)
                else Modifier
            )
            .testTag("storage_item_${item.driveFileId}"),
        shape = SettingsCardShape,
        color = if (chooseMode && selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            settingsGroupSurfaceColor(AuroraGlassTint.CYAN)
        },
        border = if (chooseMode && selected) null else settingsGroupBorder(AuroraGlassTint.CYAN)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (chooseMode) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = { onToggleSelect() },
                    modifier = Modifier.size(48.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(badgeColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.DriveFileMove,
                        contentDescription = null,
                        tint = badgeColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = item.name.ifBlank { "Story file" },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = badgeColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = item.status.label,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = StorageRules.formatBytes(item.sizeBytes),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!chooseMode) {
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("delete_storage_item_${item.driveFileId}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete file",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
