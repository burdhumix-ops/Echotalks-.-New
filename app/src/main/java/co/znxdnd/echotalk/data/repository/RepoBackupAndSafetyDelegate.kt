package co.znxdnd.echotalk.data.repository

import android.content.Context
import android.util.Log
import co.znxdnd.echotalk.data.model.AdminVaultEntry
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.storage.ConflictResolutionEngine
import co.znxdnd.echotalk.data.storage.DriveBackupPayload
import co.znxdnd.echotalk.data.storage.DriveFileMetadata
import co.znxdnd.echotalk.data.storage.DriveManager
import co.znxdnd.echotalk.data.storage.LocalDataSnapshot
import co.znxdnd.echotalk.data.storage.MergeResult
import co.znxdnd.echotalk.data.storage.UserPreferencesBackup
import co.znxdnd.echotalk.ui.screens.vault.ImageIntakeResult
import co.znxdnd.echotalk.utils.ResilienceGuardian
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

internal class RepoBackupAndSafetyDelegate(private val core: RepoCore) {

    fun deleteVaultEntry(vaultId: String) {
        if (!core.guardWritable("Deleting vault entries")) return
        if (!core.isAdminOrOwnerUnlocked()) return
        core._adminVault.update { list -> list.filter { it.id != vaultId } }
    }

    fun clearVault() {
        if (!core.guardWritable("Clearing vault")) return
        if (!core.isAdminOrOwnerUnlocked()) return
        core._adminVault.value = emptyList()
    }

    fun submitVerificationRequest(userId: String, photoUrl: String, autoConfirm: Boolean = false): Boolean {
        if (!core.guardWritable("Submitting verification")) return false
        if (photoUrl.isBlank()) return false
        val status = "pending"
        val verified = false

        core._users.update { list ->
            list.map { u ->
                if (u.id == userId) {
                    u.copy(
                        isVerified = verified,
                        verificationStatus = status,
                        verificationPhotoUrl = photoUrl,
                        verificationSubmittedAt = System.currentTimeMillis()
                    )
                } else u
            }
        }
        if (core._currentUser.value.id == userId) {
            core._currentUser.update {
                it.copy(
                    isVerified = verified,
                    verificationStatus = status,
                    verificationPhotoUrl = photoUrl,
                    verificationSubmittedAt = System.currentTimeMillis()
                )
            }
        }
        return true
    }

    fun syncCurrentUserVerificationFromStatus(isVerified: Boolean, verificationStatus: String) {
        val resolvedStatus = verificationStatus.ifBlank { if (isVerified) "verified" else "none" }
        core._currentUser.update { current ->
            current.copy(isVerified = isVerified, verificationStatus = resolvedStatus)
        }
        val uid = core._currentUser.value.id
        if (uid.isNotBlank()) {
            core._users.update { list ->
                list.map { u ->
                    if (u.id == uid) u.copy(isVerified = isVerified, verificationStatus = resolvedStatus) else u
                }
            }
        }
    }

    fun adminSetVerification(adminUserId: String, targetUserId: String, approve: Boolean): Boolean {
        if (!core.guardWritable("Verification updates")) return false
        val admin = core._users.value.find { it.id == adminUserId } ?: core._currentUser.value
        if (!core.isAdminOrOwnerUnlocked() || (admin.role != "owner" && admin.role != "admin")) {
            return false
        }
        val target = core._users.value.find { it.id == targetUserId }
        if (target != null && (target.isOfficialOwner || target.role == "owner") && !admin.isOfficialOwner && admin.role != "owner") {
            return false
        }
        val status = if (approve) "approved" else "rejected"
        core._users.value = core._users.value.map { u ->
            if (u.id == targetUserId) u.copy(isVerified = approve, verificationStatus = status) else u
        }
        if (core._currentUser.value.id == targetUserId) {
            core._currentUser.value = core._currentUser.value.copy(isVerified = approve, verificationStatus = status)
        }
        if (core.isCloudSyncActive()) {
            core.ioScope.launch { core.supabaseRepo.adminSetProfileVerification(targetUserId, approve) }
        }
        return true
    }

    fun resolveDataConflict(driveBackup: DriveBackupPayload): MergeResult {
        val currentDms = core._dms.value
        val allLocalMessages = currentDms.values.flatten()
        val localPrefs = UserPreferencesBackup(
            themeId = core._theme.value.id,
            lastUpdatedIso = core._preferencesLastUpdatedIso
        )
        val offlineMessages = core._pendingSyncQueue.value.map {
            ChatMessage(id = it.id, sender = core._currentUser.value.name, text = it.payloadDesc, status = "sent")
        }
        val localSnapshot = LocalDataSnapshot(
            messages = allLocalMessages,
            chatHistory = currentDms,
            preferences = localPrefs,
            offlineQueue = offlineMessages
        )
        val result = ConflictResolutionEngine.resolveDataConflict(localSnapshot, driveBackup)
        core._dms.value = result.mergedChatHistory

        val targetTheme = AppTheme.entries.find { it.id == result.mergedPreferences.themeId }?.pickerReplacement()
        if (targetTheme != null && targetTheme != core._theme.value) {
            core._theme.value = targetTheme
            core._preferencesLastUpdatedIso = result.mergedPreferences.lastUpdatedIso
        }
        return result
    }

    fun restoreFromDriveBackup(driveBackup: DriveBackupPayload): MergeResult = resolveDataConflict(driveBackup)

    fun createBackupPayload(): DriveBackupPayload {
        val currentDms = core._dms.value
        val prefs = UserPreferencesBackup(
            themeId = core._theme.value.id,
            bubbleAccentId = "default",
            soundscapePreset = "rain",
            notificationsEnabled = true,
            lastUpdatedIso = UserPreferencesBackup.getCurrentIsoTimestamp()
        )
        return DriveBackupPayload(
            backupVersion = 1,
            timestamp = System.currentTimeMillis(),
            lastUpdatedIso = prefs.lastUpdatedIso,
            userPreferences = prefs,
            chatHistory = currentDms,
            offlineQueue = emptyList(),
            gameAchievements = mapOf("chess_wins" to 14, "mafia_wins" to 8),
            secondaryPhotos = core._currentUser.value.photos.drop(1),
            driveFileId = "drive-vault-${System.currentTimeMillis()}"
        )
    }

    suspend fun backupToDriveResult(context: Context): Result<DriveFileMetadata> {
        val payload = createBackupPayload()
        val driveMgr = DriveManager.getInstance(context)
        val result = driveMgr.saveBackup(payload)
        if (result.isSuccess) {
            core._lastDriveBackupStatus.value = driveMgr.lastBackupStatus.value
        }
        return result
    }

    suspend fun backupToDriveSilent(context: Context): DriveBackupPayload {
        val payload = createBackupPayload()
        val driveMgr = DriveManager.getInstance(context)
        val metadata = driveMgr.saveBackup(payload).getOrThrow()
        core._lastDriveBackupStatus.value = driveMgr.lastBackupStatus.value
        return payload.copy(driveFileId = metadata.id)
    }

    suspend fun restoreChatHistoryFromDriveResult(context: Context): Result<MergeResult?> {
        val driveMgr = DriveManager.getInstance(context)
        val backupResult = driveMgr.fetchLatestBackup()
        if (backupResult.isFailure) {
            return Result.failure(backupResult.exceptionOrNull() ?: IllegalStateException("Drive restore failed"))
        }
        val payload = backupResult.getOrNull() ?: return Result.success(null)
        val merged = resolveDataConflict(payload)
        core._lastDriveBackupStatus.value = driveMgr.lastBackupStatus.value
        return Result.success(merged)
    }

    suspend fun restoreChatHistoryFromDrive(context: Context): MergeResult? =
        restoreChatHistoryFromDriveResult(context).getOrNull()

    fun submitSafetyReport(targetUser: String, reason: String): Boolean {
        if (!core.guardWritable("Submitting safety reports")) return false
        val cleanTarget = targetUser.trim()
        val cleanReason = reason.trim()
        if (cleanTarget.isEmpty() || cleanReason.isEmpty()) return false
        val entry = AdminVaultEntry(
            id = "report-${System.currentTimeMillis()}",
            originalMsgId = "user-report-${System.currentTimeMillis()}",
            timestamp = core.now(),
            sender = core._currentUser.value.name,
            target = cleanTarget,
            mediaUrl = cleanReason,
            isDoodle = false,
            caption = "Safety Report: $cleanReason",
            openedByRecipient = false
        )
        core._sysSecVaultQueue.update { listOf(entry) + it }
        core._adminVault.update { listOf(entry) + it }
        Log.i("EchoTalkRepository", "Safety report submitted")
        return true
    }

    suspend fun uploadChatImageWithSafetyIntake(
        context: Context,
        localPathOrUri: String,
        sourceKind: String,
        partnerId: String? = null,
        roomId: String? = null,
        isDoodle: Boolean = false
    ): Result<ImageIntakeResult> {
        if (!core.guardWritable("Uploading media")) {
            return Result.failure(SecurityException("Action disabled in preview mode"))
        }
        if (!core.isCloudSyncActive()) {
            return Result.success(
                ImageIntakeResult(decision = "offline", blurred = false, blocked = false, mediaUrl = localPathOrUri)
            )
        }
        val opKey = "img-${UUID.randomUUID()}"
        core._chatUploadProgress.update { it + (opKey to 0.25f) }
        return try {
            core.supabaseRepo.uploadChatImageWithSafetyIntake(
                context = context,
                localPathOrUri = localPathOrUri,
                sourceKind = sourceKind,
                partnerId = partnerId,
                roomId = roomId,
                isDoodle = isDoodle
            )
        } finally {
            core._chatUploadProgress.update { it - opKey }
        }
    }

    suspend fun uploadChatVideoFile(localFilePath: String): Result<String> {
        if (!core.guardWritable("Uploading video")) {
            return Result.failure(SecurityException("Action disabled in preview mode"))
        }
        if (!core.isCloudSyncActive()) return Result.success(localFilePath)
        val opKey = "vid-${UUID.randomUUID()}"
        core._chatUploadProgress.update { it + (opKey to 0.25f) }
        return try {
            core.supabaseRepo.uploadChatVideoFile(localFilePath)
        } finally {
            core._chatUploadProgress.update { it - opKey }
        }
    }

    suspend fun uploadChatAudioFile(localFilePath: String): Result<String> {
        if (!core.guardWritable("Uploading voice note")) {
            return Result.failure(SecurityException("Action disabled in preview mode"))
        }
        if (!core.isCloudSyncActive()) return Result.success(localFilePath)
        val opKey = "aud-${UUID.randomUUID()}"
        core._chatUploadProgress.update { it + (opKey to 0.25f) }
        return try {
            core.supabaseRepo.uploadChatAudioFile(localFilePath)
        } finally {
            core._chatUploadProgress.update { it - opKey }
        }
    }

    suspend fun submitSafetyVaultReport(
        subjectUserId: String?,
        subjectIdentifier: String = "",
        reasonCode: String,
        itemKind: String = "text",
        itemRef: String = "",
        itemText: String = "",
        contextKind: String = "profile",
        messageId: String? = null,
        partnerId: String? = null,
        roomId: String? = null
    ): Result<String> {
        if (!core.guardWritable("Submitting safety reports")) {
            return Result.failure(SecurityException("Action disabled in preview mode"))
        }
        if (!core.isCloudSyncActive()) {
            return Result.failure(IllegalStateException("Connect to the internet to submit a Safety Vault report."))
        }
        val cleanHandle = subjectIdentifier.trim().removePrefix("@")
        val resolvedUid = subjectUserId?.takeIf { it.isNotBlank() }
            ?: core._users.value.find {
                it.id == cleanHandle ||
                    it.handle.removePrefix("@").equals(cleanHandle, ignoreCase = true) ||
                    it.name.equals(subjectIdentifier.trim(), ignoreCase = true)
            }?.id
            ?: core.supabaseRepo.resolveProfileIdByHandleOrName(subjectIdentifier)
            ?: return Result.failure(IllegalArgumentException("Member not found. Enter a valid handle or user ID."))

        return core.supabaseRepo.submitSafetyReport(
            subjectUserId = resolvedUid,
            reasonCode = reasonCode,
            itemKind = itemKind,
            itemRef = itemRef,
            itemText = itemText,
            contextKind = contextKind,
            messageId = messageId,
            partnerId = partnerId,
            roomId = roomId
        )
    }

    fun submitDiagnosticReport(description: String): String? {
        val clean = description.trim()
        if (clean.isEmpty()) return null
        val schemaState = ResilienceGuardian.status.value.schemaState.name
        val queueSize = core._pendingSyncQueue.value.size
        val summary = "schema=$schemaState, offline=${core._isOffline.value}, queued=$queueSize, role=${core._currentUser.value.role}"
        Log.i("EchoTalkDiagnostics", "Report: $clean | $summary")
        return summary
    }
}
