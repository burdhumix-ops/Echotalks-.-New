package co.znxdnd.echotalk.ui.screens.settings

import android.view.HapticFeedbackConstants
import co.znxdnd.echotalk.utils.EchoHapticManager
import co.znxdnd.echotalk.utils.EchoHaptics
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
import androidx.compose.material3.Switch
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
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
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
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = floatingBottomClearance + 16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = Color(0x28E8A5C8)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Owner Command Center", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE8A5C8))
                        if (currentUser.isOfficialOwner || isOwner) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0x33F59E0B)
                            ) {
                                Text(
                                    text = if (currentUser.isOfficialOwner) "OFFICIAL OWNER" else "OWNER",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFF59E0B),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item {
            OutlinedButton(
                onClick = onChangePassword,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("owner_change_password_button")
            ) {
                Icon(
                    imageVector = Icons.Default.LockReset,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Change Account Password", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        if (isSafetyReviewer) {
            item {
                Button(
                    onClick = onOpenSafetyVault,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("owner_open_safety_vault_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = "Open Safety Review Vault",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Safety Review Vault", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (hasVerificationReviewerRole) {
            item {
                OutlinedButton(
                    onClick = onOpenVerificationReview,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("owner_open_verification_review_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = "Open blue tick verification review",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Blue tick review", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (isOwner) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("owner_preview_as_user_section"),
                    shape = RoundedCornerShape(14.dp),
                    color = echoAdaptiveSurfaceColor(AuroraGlassTint.VIOLET, MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Preview as User (Read-Only)",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Inspect app UI & themes as an active user without altering accounts or reading private messages.",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
                            placeholder = { Text("Search active user or @handle", fontSize = 12.sp) },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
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
                                label = { Text("Current Theme", fontSize = 10.sp) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                            AppTheme.entries.take(5).forEach { themeOption ->
                                FilterChip(
                                    selected = selectedPreviewTheme == themeOption,
                                    onClick = { selectedPreviewTheme = themeOption },
                                    label = { Text(themeOption.displayName, fontSize = 10.sp) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }

                        if (activePreviewCandidates.isEmpty()) {
                            Text(
                                text = "No matching active users loaded yet. Tap refresh to sync from Supabase.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            activePreviewCandidates.take(8).forEach { member ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(member.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                "${member.handle} • ${member.role}",
                                                fontSize = 10.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("preview_user_${member.id}")
                                        ) {
                                            Text("Preview", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                OutlinedButton(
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
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("owner_toggle_audit_log_button")
                ) {
                    Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (showAuditLog) "Hide Owner Audit Log" else "View Owner Audit Log",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (showAuditLog) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            when {
                                isLoadingAuditLog -> Text("Loading audit trail...", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                !auditLogError.isNullOrBlank() -> Text(auditLogError!!, fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
                                auditLogEntries.isEmpty() -> Text("No recorded owner audit events yet.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                else -> auditLogEntries.take(15).forEach { entry ->
                                    Text(
                                        text = "${entry.action} • ${entry.targetUserId ?: "system"} • ${entry.createdAt.take(19)}",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = onOpenVault,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Inspect Owner Quarantine Vault", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = echoAdaptiveSurfaceColor(AuroraGlassTint.VIOLET, MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Simulated Offline Mode", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = if (isOffline) {
                                    "Device offline: writes stored in SQLite with 0ms latency"
                                } else {
                                    "Device online: live socket network sync active"
                                },
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isOffline,
                            onCheckedChange = {
                                EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                                repository.toggleOfflineMode()
                            }
                        )
                    }
                }
            }
        }
    }
}
