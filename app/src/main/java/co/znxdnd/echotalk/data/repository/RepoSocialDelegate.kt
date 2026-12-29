package co.znxdnd.echotalk.data.repository

import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.FriendRequestCardItem
import co.znxdnd.echotalk.data.model.RequestDirection
import co.znxdnd.echotalk.data.model.RequestOutcome
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.remote.ProfilePresenceSnapshot
import co.znxdnd.echotalk.utils.AppDispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal class RepoSocialDelegate(private val core: RepoCore) {

    fun applyRealtimePresenceUpdate(
        realtimeOnlineIds: Set<String>,
        profileSnapshots: Map<String, ProfilePresenceSnapshot> = emptyMap(),
        nowMillis: Long = System.currentTimeMillis()
    ) {
        core.seenRealtimePresenceUsers.addAll(realtimeOnlineIds)

        val updatedUsers = core._users.value.map { user ->
            val snapshot = profileSnapshots[user.id]
            val privacyHidden = snapshot != null && (!snapshot.showOnlineStatus || snapshot.ghostMode)
            val isRealtimeOnline = realtimeOnlineIds.contains(user.id)
            val wasInRealtime = core.seenRealtimePresenceUsers.contains(user.id)

            val newOnline: Boolean
            val newLastSeen: Long?
            when {
                privacyHidden -> {
                    newOnline = false; newLastSeen = null
                }
                isRealtimeOnline -> {
                    newOnline = true; newLastSeen = snapshot?.lastSeenAtMillis ?: user.lastSeenAtMillis
                }
                wasInRealtime -> {
                    newOnline = false
                    newLastSeen = snapshot?.lastSeenAtMillis ?: if (user.online) nowMillis else user.lastSeenAtMillis
                }
                snapshot != null -> {
                    newOnline = snapshot.effectiveOnline
                    newLastSeen = snapshot.lastSeenAtMillis ?: if (user.online && !snapshot.effectiveOnline) nowMillis else user.lastSeenAtMillis
                }
                else -> {
                    newOnline = user.online; newLastSeen = user.lastSeenAtMillis
                }
            }
            if (newOnline != user.online || newLastSeen != user.lastSeenAtMillis) {
                user.copy(online = newOnline, lastSeenAtMillis = newLastSeen)
            } else user
        }
        if (updatedUsers != core._users.value) {
            core._users.value = core.syncCrewOnlineFirst(updatedUsers)
        }
        val cur = core._currentUser.value
        val selfAllowOnline = core._settings.value.onlineStatus && !core._settings.value.ghostMode
        val selfRealtimeOnline = selfAllowOnline && realtimeOnlineIds.contains(cur.id)
        if (selfRealtimeOnline && !cur.online) {
            core._currentUser.value = cur.copy(online = true)
        } else if (!selfAllowOnline && cur.online) {
            core._currentUser.value = cur.copy(online = false)
        }
    }

    fun sanitizeCurrentUserInvariants(): Boolean {
        val current = core._currentUser.value
        val validDmPerms = setOf("everyone", "approved connections", "friends_only", "friends", "nobody")
        var repaired = false
        val cleanName = current.name.ifBlank { repaired = true; "EchoTalker" }
        val cleanAge = current.age.coerceIn(18, 120).also { if (it != current.age) repaired = true }
        val cleanRole = current.role.lowercase().let { r ->
            if (r in setOf("member", "admin", "owner")) r else { repaired = true; "member" }
        }
        if (cleanRole != "owner" && cleanRole != "admin" && core._safetyReviewerRole.value.isNullOrBlank() && core._isRoleGatewayUnlocked.value) {
            core._isRoleGatewayUnlocked.value = false
            repaired = true
        }
        val currentDmPerm = core._settings.value.dmPermissions
        if (currentDmPerm.trim().lowercase() !in validDmPerms) {
            core._settings.value = core._settings.value.copy(dmPermissions = "Everyone")
            repaired = true
        }
        if (repaired) {
            core._currentUser.value = current.copy(name = cleanName, age = cleanAge, role = cleanRole)
        }
        return repaired
    }

    suspend fun refreshCrewSuspend(): Result<List<User>> = withContext(AppDispatchers.io) {
        if (!core.isCloudSyncActive()) {
            if (core.isLocalFixtureActive || core._isPreSignInPreviewSession.value) {
                core._crewLoadState.value = CrewLoadState.LOADED
                core._crewLoadError.value = null
                return@withContext Result.success(core._users.value)
            }
            return@withContext Result.failure(IllegalStateException("Not signed in."))
        }
        val expectedOwner = core.resolveCanonicalAccountId()
            ?: return@withContext Result.failure(IllegalStateException("Not authenticated."))
        core._crewLoadState.value = CrewLoadState.LOADING
        core._crewLoadError.value = null
        core.supabaseRepo.fetchDiscoverCrew()
            .onSuccess { remoteCrew ->
                if (core.resolveCanonicalAccountId() == expectedOwner) {
                    core._users.value = core.syncCrewOnlineFirst(remoteCrew)
                    core._friendRequesterIds.value = core.supabaseRepo.getLatestFriendshipRequesterIds()
                    core._friendRequestTimestamps.value = core.supabaseRepo.getLatestFriendshipTimestamps()
                    core._declinedRequestPartnerIds.value = remoteCrew.filter { it.friendStatus == "declined" }.map { it.id }.toSet()
                    core._crewLoadState.value = CrewLoadState.LOADED
                    core._crewLoadError.value = null
                }
            }
            .onFailure { err ->
                if (core.resolveCanonicalAccountId() == expectedOwner) {
                    core._crewLoadState.value = CrewLoadState.ERROR
                    core._crewLoadError.value = err.message?.takeIf { it.isNotBlank() }
                        ?: "Could not load conversations and requests."
                }
            }
    }

    suspend fun acceptRequestSuspend(userId: String): Result<Unit> = withContext(AppDispatchers.io) {
        if (!core.guardWritable("Accepting message requests")) {
            return@withContext Result.failure(IllegalStateException("Read-only session"))
        }
        if (!core.tryAcquireFriendMutation(userId)) {
            return@withContext Result.failure(IllegalStateException("Request already in progress."))
        }
        try {
            if (core.isCloudSyncActive()) {
                val friendRes = withTimeoutOrNull(10_000L) {
                    core.supabaseRepo.respondToFriendship(userId, accept = true)
                } ?: return@withContext Result.failure(IllegalStateException("Connection timed out while accepting request. Please try again."))
                friendRes.exceptionOrNull()?.let { return@withContext Result.failure(it) }
                if (friendRes.getOrNull() != "accepted") {
                    return@withContext Result.failure(IllegalStateException("Friend request was not accepted by the server."))
                }
            }
            val nowMs = System.currentTimeMillis()
            val reqId = core._friendRequesterIds.value[userId] ?: userId
            val targetSnapshot = core._users.value.firstOrNull { it.id == userId }
                ?.copy(isFriend = true, friendStatus = "accepted", reqCount = 0)
            core._declinedRequestPartnerIds.update { it - userId }
            core._canceledRequestPartnerIds.update { it - userId }
            core._friendRequestTimestamps.update { it + (userId to nowMs) }
            if (targetSnapshot != null) {
                core._requestHistorySnapshots.update {
                    it + (userId to FriendRequestCardItem(
                        user = targetSnapshot,
                        direction = if (reqId == core._currentUser.value.id) RequestDirection.SENT else RequestDirection.RECEIVED,
                        outcome = RequestOutcome.ACCEPTED,
                        timestampMillis = nowMs,
                        requesterId = reqId
                    ))
                }
            }
            if (core._users.value.any { it.id == userId }) {
                core._users.update { list ->
                    list.map { if (it.id == userId) it.copy(isFriend = true, friendStatus = "accepted", reqCount = 0) else it }
                }
            } else if (core.isCloudSyncActive()) {
                core.supabaseRepo.fetchUserProfileById(userId).getOrNull()?.let { singleProfile ->
                    val acceptedProfile = singleProfile.copy(isFriend = true, friendStatus = "accepted", reqCount = 0)
                    core._users.update { list ->
                        if (list.any { it.id == userId }) list.map { if (it.id == userId) acceptedProfile else it }
                        else list + acceptedProfile
                    }
                }
            }
            Result.success(Unit)
        } finally {
            core.releaseFriendMutation(userId)
        }
    }

    suspend fun declineRequestSuspend(userId: String): Result<Unit> = withContext(AppDispatchers.io) {
        if (!core.guardWritable("Declining message requests")) {
            return@withContext Result.failure(IllegalStateException("Read-only session"))
        }
        if (!core.tryAcquireFriendMutation(userId)) {
            return@withContext Result.failure(IllegalStateException("Request already in progress."))
        }
        try {
            if (core.isCloudSyncActive()) {
                val friendRes = withTimeoutOrNull(18_000L) {
                    core.supabaseRepo.respondToFriendship(userId, accept = false)
                } ?: return@withContext Result.failure(IllegalStateException("Connection timed out while declining request. Please try again."))
                friendRes.exceptionOrNull()?.let { return@withContext Result.failure(it) }
                if (friendRes.getOrNull() != "declined") {
                    return@withContext Result.failure(IllegalStateException("Friend request was not declined by the server."))
                }
            }
            val nowMs = System.currentTimeMillis()
            val reqId = core._friendRequesterIds.value[userId] ?: userId
            val targetSnapshot = core._users.value.firstOrNull { it.id == userId }
                ?.copy(isFriend = false, friendStatus = "declined", reqCount = 0)
            core._declinedRequestPartnerIds.update { it + userId }
            core._canceledRequestPartnerIds.update { it - userId }
            core._friendRequestTimestamps.update { it + (userId to nowMs) }
            if (targetSnapshot != null) {
                core._requestHistorySnapshots.update {
                    it + (userId to FriendRequestCardItem(
                        user = targetSnapshot,
                        direction = if (reqId == core._currentUser.value.id) RequestDirection.SENT else RequestDirection.RECEIVED,
                        outcome = RequestOutcome.DECLINED,
                        timestampMillis = nowMs,
                        requesterId = reqId
                    ))
                }
            }
            core._friendRequesterIds.update { it - userId }
            core._users.update { list -> list.filter { it.id != userId } }
            core._dms.update { it - userId }
            Result.success(Unit)
        } finally {
            core.releaseFriendMutation(userId)
        }
    }

    suspend fun cancelFriendRequestSuspend(userId: String): Result<Unit> = withContext(AppDispatchers.io) {
        if (!core.guardWritable("Canceling friend requests")) {
            return@withContext Result.failure(IllegalStateException("Read-only session"))
        }
        if (!core.tryAcquireFriendMutation(userId)) {
            return@withContext Result.failure(IllegalStateException("Request already in progress."))
        }
        try {
            if (core.isCloudSyncActive()) {
                val res = withTimeoutOrNull(18_000L) {
                    core.supabaseRepo.cancelFriendshipRequest(userId)
                } ?: return@withContext Result.failure(IllegalStateException("Connection timed out while canceling request. Please try again."))
                res.exceptionOrNull()?.let { return@withContext Result.failure(it) }
            }
            val nowMs = System.currentTimeMillis()
            val selfId = core.resolveCanonicalAccountId() ?: core._currentUser.value.id
            val targetSnapshot = core._users.value.firstOrNull { it.id == userId }
                ?.copy(friendStatus = "none", isFriend = false, reqCount = 0)
            core._declinedRequestPartnerIds.update { it - userId }
            core._canceledRequestPartnerIds.update { it + userId }
            core._friendRequestTimestamps.update { it + (userId to nowMs) }
            if (targetSnapshot != null) {
                core._requestHistorySnapshots.update {
                    it + (userId to FriendRequestCardItem(
                        user = targetSnapshot,
                        direction = RequestDirection.SENT,
                        outcome = RequestOutcome.CANCELED,
                        timestampMillis = nowMs,
                        requesterId = selfId
                    ))
                }
            }
            core._friendRequesterIds.update { it - userId }
            core._users.update { list ->
                list.map {
                    if (it.id == userId && it.friendStatus == "pending") it.copy(friendStatus = "none", isFriend = false, reqCount = 0) else it
                }
            }
            Result.success(Unit)
        } finally {
            core.releaseFriendMutation(userId)
        }
    }

    fun applyRealtimeFriendshipEvent(
        partnerId: String,
        requesterId: String,
        status: String,
        expectedOwner: String? = core.resolveCanonicalAccountId()
    ) {
        if (partnerId.isBlank()) return
        if (expectedOwner != null && core.resolveCanonicalAccountId() != expectedOwner) return

        when (status) {
            "accepted" -> {
                val nowMs = System.currentTimeMillis()
                core._declinedRequestPartnerIds.update { it - partnerId }
                core._canceledRequestPartnerIds.update { it - partnerId }
                core._friendRequestTimestamps.update { it + (partnerId to nowMs) }
                if (requesterId.isNotBlank()) core._friendRequesterIds.update { it + (partnerId to requesterId) }
                val selfId = core.resolveCanonicalAccountId() ?: core._currentUser.value.id
                core._users.value.firstOrNull { it.id == partnerId }?.copy(isFriend = true, friendStatus = "accepted", reqCount = 0)?.let { snap ->
                    core._requestHistorySnapshots.update {
                        it + (partnerId to FriendRequestCardItem(
                            user = snap,
                            direction = if (requesterId == selfId) RequestDirection.SENT else RequestDirection.RECEIVED,
                            outcome = RequestOutcome.ACCEPTED,
                            timestampMillis = nowMs,
                            requesterId = requesterId
                        ))
                    }
                }
                if (core._users.value.any { it.id == partnerId }) {
                    core._users.update { list ->
                        list.map { if (it.id == partnerId) it.copy(isFriend = true, friendStatus = "accepted", reqCount = 0) else it }
                    }
                } else if (core.isCloudSyncActive()) {
                    core.sessionIoScope.launch {
                        val fetched = core.supabaseRepo.fetchUserProfileById(partnerId).getOrNull() ?: return@launch
                        if (core.resolveCanonicalAccountId() != expectedOwner) return@launch
                        val accepted = fetched.copy(isFriend = true, friendStatus = "accepted", reqCount = 0)
                        core._users.update { list -> if (list.any { it.id == partnerId }) list else list + accepted }
                    }
                }
            }
            "declined" -> {
                val nowMs = System.currentTimeMillis()
                val selfId = core.resolveCanonicalAccountId() ?: core._currentUser.value.id
                val existingRequester = requesterId.ifBlank { core._friendRequesterIds.value[partnerId].orEmpty() }
                core._declinedRequestPartnerIds.update { it + partnerId }
                core._canceledRequestPartnerIds.update { it - partnerId }
                core._friendRequestTimestamps.update { it + (partnerId to nowMs) }
                core._friendRequesterIds.update { it - partnerId }
                core._users.value.firstOrNull { it.id == partnerId }?.let { u ->
                    core._requestHistorySnapshots.update {
                        it + (partnerId to FriendRequestCardItem(
                            user = u.copy(isFriend = false, friendStatus = "declined", reqCount = 0),
                            direction = if (existingRequester == selfId) RequestDirection.SENT else RequestDirection.RECEIVED,
                            outcome = RequestOutcome.DECLINED,
                            timestampMillis = nowMs,
                            requesterId = existingRequester
                        ))
                    }
                }
                core._users.update { list ->
                    list.map { if (it.id == partnerId) it.copy(isFriend = false, friendStatus = "declined", reqCount = 0) else it }
                }
            }
            "pending" -> {
                val nowMs = System.currentTimeMillis()
                core._declinedRequestPartnerIds.update { it - partnerId }
                core._canceledRequestPartnerIds.update { it - partnerId }
                core._friendRequestTimestamps.update { it + (partnerId to nowMs) }
                if (requesterId.isNotBlank()) core._friendRequesterIds.update { it + (partnerId to requesterId) }
                if (core._users.value.any { it.id == partnerId }) {
                    core._users.update { list ->
                        list.map { if (it.id == partnerId) it.copy(isFriend = false, friendStatus = "pending") else it }
                    }
                } else if (core.isCloudSyncActive()) {
                    core.sessionIoScope.launch {
                        val fetched = core.supabaseRepo.fetchUserProfileById(partnerId).getOrNull() ?: return@launch
                        if (core.resolveCanonicalAccountId() != expectedOwner) return@launch
                        val pending = fetched.copy(isFriend = false, friendStatus = "pending")
                        core._users.update { list -> if (list.any { it.id == partnerId }) list else list + pending }
                    }
                }
            }
            else -> {
                val nowMs = System.currentTimeMillis()
                val prevRequester = core._friendRequesterIds.value[partnerId].orEmpty()
                val selfId = core.resolveCanonicalAccountId() ?: core._currentUser.value.id
                val wasSentByMe = prevRequester == selfId || requesterId == selfId
                core._declinedRequestPartnerIds.update { it - partnerId }
                if (wasSentByMe) {
                    core._canceledRequestPartnerIds.update { it + partnerId }
                    core._users.value.firstOrNull { it.id == partnerId }?.let { u ->
                        core._requestHistorySnapshots.update {
                            it + (partnerId to FriendRequestCardItem(
                                user = u.copy(isFriend = false, friendStatus = "none", reqCount = 0),
                                direction = RequestDirection.SENT,
                                outcome = RequestOutcome.CANCELED,
                                timestampMillis = nowMs,
                                requesterId = selfId
                            ))
                        }
                    }
                }
                core._friendRequestTimestamps.update { it + (partnerId to nowMs) }
                core._friendRequesterIds.update { it - partnerId }
                core._users.update { list ->
                    list.map { if (it.id == partnerId) it.copy(isFriend = false, friendStatus = "none", reqCount = 0) else it }
                }
            }
        }
    }

    fun toggleLikeUser(userId: String): Boolean {
        if (!core.guardWritable("Liking users")) return false
        var isNowLiked = false
        var wasLiked = false
        core._users.value = core._users.value.map { u ->
            if (u.id == userId) {
                wasLiked = u.isLiked
                isNowLiked = !u.isLiked
                val newCount = if (isNowLiked) u.likesCount + 1 else (u.likesCount - 1).coerceAtLeast(0)
                u.copy(isLiked = isNowLiked, likesCount = newCount)
            } else u
        }
        if (core.isCloudSyncActive()) {
            core.ioScope.launch { core.supabaseRepo.toggleProfileLike(userId, currentlyLiked = wasLiked) }
        }
        return isNowLiked
    }

    suspend fun sendFriendRequestSuspend(userId: String, confirmedByUser: Boolean = true): Result<String> {
        if (!core.guardWritable("Friend requests")) return Result.failure(IllegalStateException("Read-only session"))
        if (!confirmedByUser) return Result.failure(IllegalStateException("User confirmation is required before sending a friend request."))
        val selfId = core.resolveCanonicalAccountId() ?: core._currentUser.value.id
        if (userId.isBlank() || userId == selfId) return Result.failure(IllegalArgumentException("Invalid target user."))
        if (core._settings.value.blockedUsers.contains(userId)) {
            return Result.failure(SecurityException("Cannot send request: this user is blocked. Unblock them first."))
        }
        if (!core.tryAcquireFriendMutation(userId)) return Result.failure(IllegalStateException("Friend request already in progress."))
        try {
            val nowMs = System.currentTimeMillis()
            if (!core.isCloudSyncActive()) {
                val target = core._users.value.firstOrNull { it.id == userId }
                val existingRequester = core._friendRequesterIds.value[userId]
                val isIncomingPending = target?.friendStatus == "pending" && existingRequester != null && existingRequester != selfId
                val nextStatus = when {
                    target?.isFriend == true || target?.friendStatus == "accepted" -> "accepted"
                    isIncomingPending -> "accepted"
                    else -> "pending"
                }
                if (nextStatus == "pending" && existingRequester == null && selfId.isNotBlank()) {
                    core._friendRequesterIds.update { it + (userId to selfId) }
                }
                core._declinedRequestPartnerIds.update { it - userId }
                core._canceledRequestPartnerIds.update { it - userId }
                core._friendRequestTimestamps.update { it + (userId to nowMs) }
                core._users.update { list ->
                    list.map { u ->
                        if (u.id == userId) u.copy(friendStatus = nextStatus, isFriend = nextStatus == "accepted", reqCount = if (nextStatus == "accepted") 0 else u.reqCount) else u
                    }
                }
                return Result.success(nextStatus)
            }
            return withContext(AppDispatchers.io) {
                val res = withTimeoutOrNull(18_000L) {
                    core.supabaseRepo.sendOrAcceptFriendship(userId)
                } ?: return@withContext Result.failure(IllegalStateException("Connection timed out while sending request. Please try again."))
                res.onSuccess { nextStatus ->
                    core._declinedRequestPartnerIds.update { it - userId }
                    core._canceledRequestPartnerIds.update { it - userId }
                    core._friendRequestTimestamps.update { it + (userId to nowMs) }
                    if (nextStatus == "pending" && selfId.isNotBlank()) {
                        core._friendRequesterIds.update { it + (userId to selfId) }
                    }
                    core._users.update { list ->
                        list.map { u ->
                            if (u.id == userId) u.copy(friendStatus = nextStatus, isFriend = nextStatus == "accepted", reqCount = if (nextStatus == "accepted") 0 else u.reqCount) else u
                        }
                    }
                }
                res
            }
        } finally {
            core.releaseFriendMutation(userId)
        }
    }

    fun sendFriendRequest(userId: String, confirmedByUser: Boolean = true) {
        if (!confirmedByUser || !core.guardWritable("Friend requests")) return
        if (!core.isCloudSyncActive()) {
            val selfId = core.resolveCanonicalAccountId() ?: core._currentUser.value.id
            if (userId.isBlank() || userId == selfId || !core.tryAcquireFriendMutation(userId)) return
            try {
                val target = core._users.value.firstOrNull { it.id == userId }
                val existingRequester = core._friendRequesterIds.value[userId]
                val isIncomingPending = target?.friendStatus == "pending" && existingRequester != null && existingRequester != selfId
                val nextStatus = when {
                    target?.isFriend == true || target?.friendStatus == "accepted" -> "accepted"
                    isIncomingPending -> "accepted"
                    else -> "pending"
                }
                if (nextStatus == "pending" && existingRequester == null && selfId.isNotBlank()) {
                    core._friendRequesterIds.update { it + (userId to selfId) }
                }
                core._declinedRequestPartnerIds.update { it - userId }
                core._users.update { list ->
                    list.map { u ->
                        if (u.id == userId) u.copy(friendStatus = nextStatus, isFriend = nextStatus == "accepted", reqCount = if (nextStatus == "accepted") 0 else u.reqCount) else u
                    }
                }
            } finally {
                core.releaseFriendMutation(userId)
            }
            return
        }
        core.sessionIoScope.launch { sendFriendRequestSuspend(userId, confirmedByUser = confirmedByUser) }
    }

    fun updateCurrentUserProfile(
        name: String,
        handle: String,
        bio: String,
        gender: String,
        age: Int,
        country: String,
        countryCode: String,
        photos: List<String>,
        bannerUrl: String,
        audioPreviewTitle: String
    ) {
        if (!core.guardWritable("Updating profile")) return
        val updated = core._currentUser.value.copy(
            name = name,
            handle = if (handle.startsWith("@")) handle else "@$handle",
            bio = bio,
            gender = gender,
            age = age,
            country = country,
            countryCode = countryCode,
            avatarUrl = photos.firstOrNull() ?: core._currentUser.value.avatarUrl,
            photos = photos,
            bannerUrl = bannerUrl,
            audioPreviewTitle = audioPreviewTitle
        )
        core._currentUser.value = updated
        core._users.update { list -> list.map { if (it.id == updated.id) updated else it } }
        core.upsertProfileWithAutoQueue(updated, core._settings.value)
    }

    fun sendVirtualGift(recipientId: String, giftName: String, giftEmoji: String): Boolean {
        if (!core.guardWritable("Sending gifts")) return false
        core._users.value.find { it.id == recipientId } ?: return false
        val giftMessage = ChatMessage(
            id = "gift-${System.currentTimeMillis()}",
            sender = core._currentUser.value.name,
            text = "Sent you a virtual gift: $giftEmoji $giftName! 🎉",
            timestamp = core.now()
        )
        core._dms.update { currentMap ->
            currentMap + (recipientId to ((currentMap[recipientId] ?: emptyList()) + giftMessage))
        }
        core._users.update { list ->
            list.map { if (it.id == recipientId) it.copy(likesCount = it.likesCount + 10) else it }
        }
        return true
    }
}
