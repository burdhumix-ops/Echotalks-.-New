package co.znxdnd.echotalk.data.repository

import android.content.Context
import co.znxdnd.echotalk.data.local.ChatSettingsStore
import co.znxdnd.echotalk.data.local.EchoSettings
import co.znxdnd.echotalk.data.local.SettingsDataStore
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.storage.UserPreferencesBackup
import co.znxdnd.echotalk.media.MusicPlaybackManager
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class RepoSettingsPrefsDelegate(private val core: RepoCore) {

    fun initSettings(context: Context) {
        if (core.chatSettingsStore == null) {
            core.chatSettingsStore = ChatSettingsStore.getInstance(context)
            core.resolveCanonicalAccountId()?.let { core.hydrateChatSettingsForOwner(it) }
        }
        if (core.settingsDataStore != null && core.settingsObserverJob?.isActive == true) return
        val ds = SettingsDataStore.getInstance(context)
        core.settingsDataStore = ds
        core.settingsObserverJob?.cancel()
        core.settingsObserverJob = core.repositoryScope.launch {
            ds.settingsFlow.collect { newSettings ->
                core._settings.value = newSettings
                core._theme.value = newSettings.theme
                core._chatBackground.value = ChatBackgroundPreset.entries.find { it.id == newSettings.chatWallpaper }
                    ?: ChatBackgroundPreset.DEFAULT
                if (newSettings.ghostMode && core._currentUser.value.online) {
                    core._currentUser.value = core._currentUser.value.copy(online = false)
                }
            }
        }
    }

    fun updateTheme(theme: AppTheme) {
        if (!core.guardWritable("Changing theme")) return
        core._theme.value = theme
        core._settings.value = core._settings.value.copy(theme = theme)
        core._preferencesLastUpdatedIso = UserPreferencesBackup.getCurrentIsoTimestamp()
        core.repositoryScope.launch {
            core.settingsDataStore?.updateTheme(theme)
        }
        core.syncPreferencesToSupabase()
    }

    fun setTheme(theme: AppTheme) {
        updateTheme(theme.pickerReplacement())
    }

    private suspend fun syncPrivacyStateToServerOrRevert(
        prevSettings: EchoSettings,
        prevUser: User,
        actionLabel: String
    ): Result<Unit> {
        val nextSettings = core._settings.value
        val nextUser = core._currentUser.value
        if (!core.isCloudSyncActive()) {
            core._privacySyncError.value = null
            return Result.success(Unit)
        }
        val res = core.supabaseRepo.updateProfilePrivacy(
            ghostMode = nextSettings.ghostMode,
            profileVisibility = nextSettings.profileVisibility,
            showOnlineStatus = nextSettings.onlineStatus,
            dmPermissions = nextSettings.dmPermissions,
            isOnline = nextUser.online
        )
        if (res.isSuccess) {
            val effectiveOnline = nextSettings.onlineStatus && !nextSettings.ghostMode
            core.supabaseRepo.setPresenceSharingEnabled(effectiveOnline)
            core.supabaseRepo.updatePresenceHeartbeat(effectiveOnline, nextSettings.ghostMode, force = true)
            core._privacySyncError.value = null
            return Result.success(Unit)
        }
        core._settings.value = prevSettings
        core._currentUser.value = prevUser
        core.settingsDataStore?.let { ds ->
            ds.updateGhostMode(prevSettings.ghostMode)
            ds.updateProfileVisibility(prevSettings.profileVisibility)
            ds.updateOnlineStatus(prevSettings.onlineStatus)
            ds.updateDmPermissions(prevSettings.dmPermissions)
        }
        val msg = res.exceptionOrNull()?.message?.takeIf { it.isNotBlank() }
            ?: "Could not save $actionLabel on the server. Please try again."
        core._privacySyncError.value = msg
        return Result.failure(IllegalStateException(msg, res.exceptionOrNull()))
    }

    suspend fun updateGhostModeSuspend(enabled: Boolean): Result<Unit> {
        if (!core.guardWritable("Updating ghost mode")) {
            return Result.failure(IllegalStateException("Read-only session"))
        }
        val prevSettings = core._settings.value
        val prevUser = core._currentUser.value
        val effectiveOnline = !enabled && prevSettings.onlineStatus
        core._settings.value = prevSettings.copy(ghostMode = enabled)
        core._currentUser.value = prevUser.copy(online = effectiveOnline)
        core.settingsDataStore?.updateGhostMode(enabled)
        return syncPrivacyStateToServerOrRevert(prevSettings, prevUser, "Ghost Mode")
    }

    fun updateGhostMode(enabled: Boolean) {
        if (!core.guardWritable("Updating ghost mode")) return
        val prevSettings = core._settings.value
        val prevUser = core._currentUser.value
        val effectiveOnline = !enabled && prevSettings.onlineStatus
        core._settings.value = prevSettings.copy(ghostMode = enabled)
        core._currentUser.value = prevUser.copy(online = effectiveOnline)
        core.repositoryScope.launch {
            core.settingsDataStore?.updateGhostMode(enabled)
            syncPrivacyStateToServerOrRevert(prevSettings, prevUser, "Ghost Mode")
        }
    }

    suspend fun updateProfileVisibilitySuspend(visible: Boolean): Result<Unit> {
        if (!core.guardWritable("Updating profile visibility")) {
            return Result.failure(IllegalStateException("Read-only session"))
        }
        val prevSettings = core._settings.value
        val prevUser = core._currentUser.value
        core._settings.value = prevSettings.copy(profileVisibility = visible)
        core.settingsDataStore?.updateProfileVisibility(visible)
        return syncPrivacyStateToServerOrRevert(prevSettings, prevUser, "Profile visibility")
    }

    fun updateProfileVisibility(visible: Boolean) {
        if (!core.guardWritable("Updating profile visibility")) return
        val prevSettings = core._settings.value
        val prevUser = core._currentUser.value
        core._settings.value = prevSettings.copy(profileVisibility = visible)
        core.repositoryScope.launch {
            core.settingsDataStore?.updateProfileVisibility(visible)
            syncPrivacyStateToServerOrRevert(prevSettings, prevUser, "Profile visibility")
        }
    }

    suspend fun updateOnlineStatusSuspend(online: Boolean): Result<Unit> {
        if (!core.guardWritable("Updating online status")) {
            return Result.failure(IllegalStateException("Read-only session"))
        }
        val prevSettings = core._settings.value
        val prevUser = core._currentUser.value
        val effectiveOnline = online && !prevSettings.ghostMode
        core._settings.value = prevSettings.copy(onlineStatus = online)
        core._currentUser.value = prevUser.copy(online = effectiveOnline)
        core.settingsDataStore?.updateOnlineStatus(online)
        return syncPrivacyStateToServerOrRevert(prevSettings, prevUser, "Online status")
    }

    fun updateOnlineStatus(online: Boolean) {
        if (!core.guardWritable("Updating online status")) return
        val prevSettings = core._settings.value
        val prevUser = core._currentUser.value
        val effectiveOnline = online && !prevSettings.ghostMode
        core._settings.value = prevSettings.copy(onlineStatus = online)
        core._currentUser.value = prevUser.copy(online = effectiveOnline)
        core.repositoryScope.launch {
            core.settingsDataStore?.updateOnlineStatus(online)
            syncPrivacyStateToServerOrRevert(prevSettings, prevUser, "Online status")
        }
    }

    fun updateReadReceipts(enabled: Boolean) {
        if (!core.guardWritable("Updating read receipts")) return
        core._settings.value = core._settings.value.copy(readReceipts = enabled)
        core.repositoryScope.launch { core.settingsDataStore?.updateReadReceipts(enabled) }
        core.syncPreferencesToSupabase()
    }

    fun updateTypingIndicators(enabled: Boolean) {
        if (!core.guardWritable("Updating typing indicators")) return
        core._settings.value = core._settings.value.copy(typingIndicators = enabled)
        if (!enabled) {
            core._typingParticipants.value = emptyMap()
            val prevActive = core._userTypingStates.value.keys.toList()
            core._userTypingStates.value = emptyMap()
            if (prevActive.isNotEmpty() && core.isCloudSyncActive()) {
                core.sessionIoScope.launch { core.supabaseRepo.broadcastTypingIndicator(false) }
            }
        }
        core.repositoryScope.launch { core.settingsDataStore?.updateTypingIndicators(enabled) }
        core.syncPreferencesToSupabase()
    }

    suspend fun updateDmPermissionsSuspend(perm: String): Result<Unit> {
        if (!core.guardWritable("Updating message privacy")) {
            return Result.failure(IllegalStateException("Read-only session"))
        }
        val prevSettings = core._settings.value
        val prevUser = core._currentUser.value
        core._settings.value = prevSettings.copy(dmPermissions = perm)
        core.settingsDataStore?.updateDmPermissions(perm)
        return syncPrivacyStateToServerOrRevert(prevSettings, prevUser, "Message request privacy")
    }

    fun updateDmPermissions(perm: String) {
        if (!core.guardWritable("Updating message privacy")) return
        val prevSettings = core._settings.value
        val prevUser = core._currentUser.value
        core._settings.value = prevSettings.copy(dmPermissions = perm)
        core.repositoryScope.launch {
            core.settingsDataStore?.updateDmPermissions(perm)
            syncPrivacyStateToServerOrRevert(prevSettings, prevUser, "Message request privacy")
        }
    }

    fun updateAskBeforeFriendRequest(enabled: Boolean) {
        if (!core.guardWritable("Updating friend request settings")) return
        core._settings.value = core._settings.value.copy(askBeforeFriendRequest = enabled)
        core.repositoryScope.launch { core.settingsDataStore?.updateAskBeforeFriendRequest(enabled) }
    }

    fun blockUser(userId: String) {
        if (!core.guardWritable("Blocking users")) return
        core._settings.value = core._settings.value.copy(blockedUsers = core._settings.value.blockedUsers + userId)
        core.repositoryScope.launch { core.settingsDataStore?.blockUser(userId) }
        if (core.isCloudSyncActive()) {
            core.ioScope.launch { core.supabaseRepo.blockUser(userId) }
        }
    }

    fun unblockUser(userId: String) {
        if (!core.guardWritable("Unblocking users")) return
        core._settings.value = core._settings.value.copy(blockedUsers = core._settings.value.blockedUsers - userId)
        core.repositoryScope.launch { core.settingsDataStore?.unblockUser(userId) }
        if (core.isCloudSyncActive()) {
            core.ioScope.launch { core.supabaseRepo.unblockUser(userId) }
        }
    }

    fun updateNotificationOption(option: String, enabled: Boolean) {
        if (!core.guardWritable("Updating notification settings")) return
        core._settings.update { s ->
            when (option) {
                "dm" -> s.copy(notifyDirectMessages = enabled)
                "msg_req" -> s.copy(notifyMessageRequests = enabled)
                "conn_req" -> s.copy(notifyConnectionRequests = enabled)
                "room_invite" -> s.copy(notifyRoomInvitations = enabled)
                "room_mentions" -> s.copy(notifyRoomMentions = enabled)
                "incoming_call" -> s.copy(notifyIncomingCalls = enabled)
                "missed_call" -> s.copy(notifyMissedCalls = enabled)
                "system" -> s.copy(notifySystem = enabled)
                "sound" -> s.copy(notificationSound = enabled)
                "vibration" -> s.copy(notificationVibration = enabled)
                else -> s
            }
        }
        core.repositoryScope.launch { core.settingsDataStore?.updateNotificationOption(option, enabled) }
        core.syncPreferencesToSupabase()
    }

    fun updateChatWallpaper(wallpaperId: String) {
        if (!core.guardWritable("Updating chat wallpaper")) return
        core._settings.update { it.copy(chatWallpaper = wallpaperId) }
        core._chatBackground.value = ChatBackgroundPreset.entries.find { it.id == wallpaperId } ?: ChatBackgroundPreset.DEFAULT
        core.repositoryScope.launch { core.settingsDataStore?.updateChatWallpaper(wallpaperId) }
        core.syncPreferencesToSupabase()
    }

    fun updateChatTextSize(size: String) {
        if (!core.guardWritable("Updating chat text size")) return
        core._settings.update { it.copy(chatTextSize = size) }
        core.repositoryScope.launch { core.settingsDataStore?.updateChatTextSize(size) }
        core.syncPreferencesToSupabase()
    }

    fun updateReduceAnimations(reduce: Boolean) {
        if (!core.guardWritable("Updating animation settings")) return
        core._settings.update { it.copy(reduceAnimations = reduce) }
        core.repositoryScope.launch { core.settingsDataStore?.updateReduceAnimations(reduce) }
    }

    fun updateEnterKeySends(enabled: Boolean) {
        if (!core.guardWritable("Updating keyboard settings")) return
        core._settings.update { it.copy(enterKeySends = enabled) }
        core.repositoryScope.launch { core.settingsDataStore?.updateEnterKeySends(enabled) }
    }

    fun updateShowTimestamps(show: Boolean) {
        if (!core.guardWritable("Updating timestamp settings")) return
        core._settings.update { it.copy(showTimestamps = show) }
        core.repositoryScope.launch { core.settingsDataStore?.updateShowTimestamps(show) }
    }

    fun updateAutoDownloadImages(enabled: Boolean) {
        if (!core.guardWritable("Updating media settings")) return
        core._settings.update { it.copy(autoDownloadImages = enabled) }
        core.repositoryScope.launch { core.settingsDataStore?.updateAutoDownloadImages(enabled) }
    }

    fun updateAutoDownloadAudio(enabled: Boolean) {
        if (!core.guardWritable("Updating media settings")) return
        core._settings.update { it.copy(autoDownloadAudio = enabled) }
        core.repositoryScope.launch { core.settingsDataStore?.updateAutoDownloadAudio(enabled) }
    }

    fun updateKeepMusicPlayingInBackground(enabled: Boolean) {
        if (!core.guardWritable("Updating music playback settings")) return
        core._settings.update { it.copy(keepMusicPlayingInBackground = enabled) }
        MusicPlaybackManager.getInstance().setKeepPlayingInBackground(enabled)
        core.repositoryScope.launch { core.settingsDataStore?.updateKeepMusicPlayingInBackground(enabled) }
    }

    fun updateAllowMobileDataTranslationPacks(enabled: Boolean) {
        if (!core.guardWritable("Updating translation pack settings")) return
        core._settings.update { it.copy(allowMobileDataTranslationPacks = enabled) }
        core.repositoryScope.launch { core.settingsDataStore?.updateAllowMobileDataTranslationPacks(enabled) }
    }

    fun updateOpenSettingsOnLaunch(enabled: Boolean) {
        if (!core.guardWritable("Updating launch settings")) return
        core._settings.update { it.copy(openSettingsOnLaunch = enabled) }
        core.repositoryScope.launch { core.settingsDataStore?.updateOpenSettingsOnLaunch(enabled) }
    }

    fun updateAllowRoomInvitations(allow: Boolean) {
        if (!core.guardWritable("Updating room invitation settings")) return
        core._settings.update { it.copy(allowRoomInvitations = allow) }
        core.repositoryScope.launch { core.settingsDataStore?.updateAllowRoomInvitations(allow) }
    }

    fun updateAllowIncomingCalls(allow: Boolean) {
        if (!core.guardWritable("Updating call settings")) return
        core._settings.update { it.copy(allowIncomingCalls = allow) }
        core.repositoryScope.launch { core.settingsDataStore?.updateAllowIncomingCalls(allow) }
        core.syncPreferencesToSupabase()
    }

    fun updateMuteRoomNotifications(mute: Boolean) {
        if (!core.guardWritable("Updating room notification settings")) return
        core._settings.update { it.copy(muteRoomNotifications = mute) }
        core.repositoryScope.launch { core.settingsDataStore?.updateMuteRoomNotifications(mute) }
    }

    fun updateChessBoardMaterial(material: String) {
        if (!core.guardWritable("Updating chess preferences")) return
        core._settings.update { it.copy(chessBoardMaterial = material) }
        core.repositoryScope.launch { core.settingsDataStore?.updateChessBoardMaterial(material) }
    }

    fun updateChessPieceSet(pieceSet: String) {
        if (!core.guardWritable("Updating chess preferences")) return
        core._settings.update { it.copy(chessPieceSet = pieceSet) }
        core.repositoryScope.launch { core.settingsDataStore?.updateChessPieceSet(pieceSet) }
    }

    fun updateChessAnimationSpeed(speed: String) {
        if (!core.guardWritable("Updating chess preferences")) return
        core._settings.update { it.copy(chessAnimationSpeed = speed) }
        core.repositoryScope.launch { core.settingsDataStore?.updateChessAnimationSpeed(speed) }
    }

    fun updateChessSoundsEnabled(enabled: Boolean) {
        if (!core.guardWritable("Updating chess preferences")) return
        core._settings.update { it.copy(chessSoundsEnabled = enabled) }
        core.repositoryScope.launch { core.settingsDataStore?.updateChessSoundsEnabled(enabled) }
    }

    fun updateChessHapticsEnabled(enabled: Boolean) {
        if (!core.guardWritable("Updating chess preferences")) return
        core._settings.update { it.copy(chessHapticsEnabled = enabled) }
        core.repositoryScope.launch { core.settingsDataStore?.updateChessHapticsEnabled(enabled) }
    }

    fun updateChessHapticsIntensity(intensity: Float) {
        if (!core.guardWritable("Updating chess preferences")) return
        val clamped = intensity.coerceIn(0f, 1.5f)
        core._settings.update { it.copy(chessHapticsIntensity = clamped) }
        core.repositoryScope.launch { core.settingsDataStore?.updateChessHapticsIntensity(clamped) }
    }

    fun updateChessPremoveEnabled(enabled: Boolean) {
        if (!core.guardWritable("Updating chess preferences")) return
        core._settings.update { it.copy(chessPremoveEnabled = enabled) }
        core.repositoryScope.launch { core.settingsDataStore?.updateChessPremoveEnabled(enabled) }
    }

    fun updateChessBreakRemindersEnabled(enabled: Boolean) {
        if (!core.guardWritable("Updating chess preferences")) return
        core._settings.update { it.copy(chessBreakRemindersEnabled = enabled) }
        core.repositoryScope.launch { core.settingsDataStore?.updateChessBreakRemindersEnabled(enabled) }
    }

    fun updateChess960Enabled(enabled: Boolean) {
        if (!core.guardWritable("Updating chess preferences")) return
        core._settings.update { it.copy(chess960Enabled = enabled) }
        core.repositoryScope.launch { core.settingsDataStore?.updateChess960Enabled(enabled) }
    }

    fun updateChessAiLevel(level: String) {
        if (!core.guardWritable("Updating chess preferences")) return
        core._settings.update { it.copy(chessAiLevel = level) }
        core.repositoryScope.launch { core.settingsDataStore?.updateChessAiLevel(level) }
    }

    fun updateChessAiPersonality(personality: String) {
        if (!core.guardWritable("Updating chess preferences")) return
        core._settings.update { it.copy(chessAiPersonality = personality) }
        core.repositoryScope.launch { core.settingsDataStore?.updateChessAiPersonality(personality) }
    }

    fun updateChessClockPreset(presetId: String) {
        if (!core.guardWritable("Updating chess preferences")) return
        core._settings.update { it.copy(chessClockPresetId = presetId) }
        core.repositoryScope.launch { core.settingsDataStore?.updateChessClockPreset(presetId) }
    }

    fun recordLocalChessResult(newRating: Int, won: Boolean?) {
        if (!core.guardWritable("Recording chess result")) return
        var nextStreakOut = 0
        var nextBestOut = 0
        core._settings.update { prev ->
            val nextStreak = when (won) {
                true -> prev.chessWinStreak + 1
                false -> 0
                null -> prev.chessWinStreak
            }
            val nextBest = maxOf(prev.chessBestWinStreak, nextStreak)
            nextStreakOut = nextStreak
            nextBestOut = nextBest
            val hist = (prev.getChessRatingHistoryList() + newRating).takeLast(30)
            prev.copy(
                chessRatingHistoryCsv = hist.joinToString(","),
                chessWinStreak = nextStreak,
                chessBestWinStreak = nextBest
            )
        }
        core.repositoryScope.launch {
            core.settingsDataStore?.recordChessGameOutcome(newRating, won, nextStreakOut, nextBestOut)
        }
    }

    fun updateQuickReactionEmoji(emoji: String) {
        if (!core.guardWritable("Updating quick reaction")) return
        val clean = emoji.trim().ifEmpty { "❤️" }
        core._settings.update { it.copy(quickReactionEmoji = clean) }
        core.repositoryScope.launch { core.settingsDataStore?.updateQuickReactionEmoji(clean) }
    }

    fun updateReactionNotificationScope(scope: String) {
        if (!core.guardWritable("Updating reaction notifications")) return
        val allowed = setOf("Everyone", "Contacts only", "Off")
        val clean = if (scope in allowed) scope else "Everyone"
        core._settings.update { it.copy(reactionNotificationScope = clean) }
        core.repositoryScope.launch { core.settingsDataStore?.updateReactionNotificationScope(clean) }
    }

    fun updateHideReactionPreview(hide: Boolean) {
        if (!core.guardWritable("Updating reaction preview")) return
        core._settings.update { it.copy(hideReactionPreview = hide) }
        core.repositoryScope.launch { core.settingsDataStore?.updateHideReactionPreview(hide) }
    }
}
