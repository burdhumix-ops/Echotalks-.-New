package co.znxdnd.echotalk.ui.screens.settings

import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.remote.OwnerAuditLogEntry
import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.components.LocalFloatingBottomBarClearance
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.activeSpecialTextPrimary
import co.znxdnd.echotalk.ui.theme.activeSpecialTextSecondary
import co.znxdnd.echotalk.utils.EchoHapticManager
import co.znxdnd.echotalk.utils.EchoHaptics
import kotlinx.coroutines.launch

@Composable
internal fun SettingsOwnerPage(
    currentUser: User,
    users: List<User>,
    isOffline: Boolean,
    repository: EchoTalkRepository,
    isOwner: Boolean,
    isSafetyReviewer: Boolean,
    hasVerificationReviewerRole: Boolean,
    onOpenVault: () -> Unit,
    onOpenSafetyVault: () -> Unit,
    onOpenVerificationReview: () -> Unit,
    onChangePassword: () -> Unit = {},
    onDismissSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    var previewSearchQuery by remember { mutableStateOf("") }
    var selectedPreviewTheme by remember { mutableStateOf<AppTheme?>(null) }
    var isRefreshingPreviewUsers by remember { mutableStateOf(false) }
    var showAuditLog by remember { mutableStateOf(false) }
    var isLoadingAuditLog by remember { mutableStateOf(false) }
    var auditLogEntries by remember { mutableStateOf<List<OwnerAuditLogEntry>>(emptyList()) }
    var auditLogError by remember { mutableStateOf<String?>(null) }

    val activePreviewCandidates = remember(users, currentUser.id, previewSearchQuery) {
        val clean = previewSearchQuery.trim()
        users.filter {
            it.id != currentUser.id &&
                it.accountState == "active" &&
                (clean.isEmpty() ||
                    it.name.contains(clean, ignoreCase = true) ||
                    it.handle.contains(clean, ignoreCase = true))
        }
    }

    val floatingBottomClearance = LocalFloatingBottomBarClearance.current
    val primaryInk = activeSpecialTextPrimary()
    val secondaryInk = activeSpecialTextSecondary()

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = floatingBottomClearance + 20.dp
        ),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SettingsGroupCard(
                tint = AuroraGlassTint.PINK,
                containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Owner Command Center",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        if (currentUser.isOfficialOwner || isOwner) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = if (currentUser.isOfficialOwner) "OFFICIAL OWNER" else "OWNER",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = if (currentUser.isOfficialOwner) {
                            "Verified Official Account (${currentUser.handle}) • Super Admin & Safety Vault Operations"
                        } else {
                            "Moderation & safety operations portal."
                        },
                        fontSize = 12.sp,
                        color = secondaryInk
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = "Operations & Security")
                SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                    SettingsGroupedNavRow(
                        icon = Icons.Default.LockReset,
                        title = "Change Account Password",
                        trailingValue = "Update",
                        rowTestTag = "owner_change_password_button",
                        onClick = onChangePassword
                    )
                    if (isSafetyReviewer) {
                        SettingsRowDivider()
                        SettingsGroupedNavRow(
                            icon = Icons.Default.VerifiedUser,
                            iconTint = MaterialTheme.colorScheme.primary,
                            title = "Safety Review Vault",
                            trailingValue = "Open",
                            rowTestTag = "owner_open_safety_vault_button",
                            onClick = onOpenSafetyVault
                        )
                    }
                    if (hasVerificationReviewerRole) {
                        SettingsRowDivider()
                        SettingsGroupedNavRow(
                            icon = Icons.Default.Shield,
                            title = "Blue tick review",
                            trailingValue = "Open",
                            rowTestTag = "owner_open_verification_review_button",
                            onClick = onOpenVerificationReview
                        )
                    }
                    if (isOwner) {
                        SettingsRowDivider()
                        SettingsGroupedNavRow(
                            icon = Icons.Default.History,
                            title = if (showAuditLog) "Hide Owner Audit Log" else "View Owner Audit Log",
                            rowTestTag = "owner_toggle_audit_log_button",
                            onClick = {
                                showAuditLog = !showAuditLog
                                if (showAuditLog && auditLogEntries.isEmpty()) {
                                    isLoadingAuditLog = true
                                    auditLogError = null
                                    coroutineScope.launch {
                                        repository.fetchOwnerAuditLogs(30)
                                            .onSuccess { entries ->
                                                auditLogEntries = entries
                                                isLoadingAuditLog = false
                                            }
                                            .onFailure { err ->
                                                auditLogError = err.message ?: "Audit log unavailable offline"
                                                isLoadingAuditLog = false
                                            }
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }

        if (isOwner && showAuditLog) {
            item {
                SettingsGroupCard(tint = AuroraGlassTint.BLUE) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val activeAuditError = auditLogError
                        when {
                            isLoadingAuditLog -> Text("Loading audit trail...", fontSize = 12.sp, color = secondaryInk)
                            !activeAuditError.isNullOrBlank() -> Text(activeAuditError, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                            auditLogEntries.isEmpty() -> Text("No recorded owner audit events yet.", fontSize = 12.sp, color = secondaryInk)
                            else -> auditLogEntries.take(15).forEach { entry ->
                                Text(
                                    text = "${entry.action} • ${entry.targetUserId ?: "system"} • ${entry.createdAt.take(19)}",
                                    fontSize = 11.5.sp,
                                    color = primaryInk
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isOwner) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingsSectionTitle(title = "User Preview")
                    SettingsGroupCard(
                        modifier = Modifier.testTag("owner_preview_as_user_section"),
                        tint = AuroraGlassTint.VIOLET
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = "Preview as User (Read-Only)",
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Inspect app UI & themes as an active user without altering accounts or reading private messages.",
                                        fontSize = 12.sp,
                                        color = secondaryInk
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        isRefreshingPreviewUsers = true
                                        coroutineScope.launch {
                                            repository.loadOwnerPreviewUsers()
                                            isRefreshingPreviewUsers = false
                                        }
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    if (isRefreshingPreviewUsers) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Default.Refresh, contentDescription = "Refresh active users", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = previewSearchQuery,
                                onValueChange = { previewSearchQuery = it },
                                placeholder = { Text("Search active user or @handle", fontSize = 13.sp) },
                                singleLine = true,
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("owner_preview_user_search")
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = selectedPreviewTheme == null,
                                    onClick = { selectedPreviewTheme = null },
                                    label = { Text("Current Theme", fontSize = 11.sp) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                                AppTheme.entries.take(5).forEach { themeOption ->
                                    FilterChip(
                                        selected = selectedPreviewTheme == themeOption,
                                        onClick = { selectedPreviewTheme = themeOption },
                                        label = { Text(themeOption.displayName, fontSize = 11.sp) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    )
                                }
                            }

                            if (activePreviewCandidates.isEmpty()) {
                                Text(
                                    text = "No matching active users loaded yet. Tap refresh to sync from Supabase.",
                                    fontSize = 12.sp,
                                    color = secondaryInk
                                )
                            } else {
                                activePreviewCandidates.take(8).forEach { member ->
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(member.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = primaryInk)
                                                Text(
                                                    "${member.handle} • ${member.role}",
                                                    fontSize = 11.sp,
                                                    color = secondaryInk
                                                )
                                            }
                                            Button(
                                                onClick = {
                                                    val result = repository.startOwnerPreviewAsUser(
                                                        target = member,
                                                        targetTheme = selectedPreviewTheme
                                                    )
                                                    if (result.isSuccess) {
                                                        onDismissSettings()
                                                    } else {
                                                        Toast.makeText(
                                                            context,
                                                            result.exceptionOrNull()?.message ?: "Preview unavailable",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                                modifier = Modifier
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .testTag("preview_user_${member.id}")
                                            ) {
                                                Text("Preview", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                SettingsGroupCard(tint = AuroraGlassTint.VIOLET) {
                    SettingsGroupedSwitchRow(
                        title = "Simulated Offline Mode",
                        subtitle = if (isOffline) {
                            "Device offline: writes stored in SQLite with 0ms latency"
                        } else {
                            "Device online: live socket network sync active"
                        },
                        checked = isOffline,
                        onCheckedChange = {
                            EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                            repository.toggleOfflineMode()
                        }
                    )
                }
            }

            item {
                Button(
                    onClick = onOpenVault,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = SettingsCardShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onError,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Inspect Owner Quarantine Vault",
                        color = MaterialTheme.colorScheme.onError,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
