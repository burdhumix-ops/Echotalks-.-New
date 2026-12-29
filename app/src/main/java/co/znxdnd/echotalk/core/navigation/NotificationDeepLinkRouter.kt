package co.znxdnd.echotalk.core.navigation

import android.content.Intent
import co.znxdnd.echotalk.data.notifications.NotificationRow
import co.znxdnd.echotalk.data.remote.ChessOnlineRepository

sealed class DeepLinkDestination {
    data class DirectMessage(val partnerId: String) : DeepLinkDestination()
    data class FriendRequest(val userId: String? = null) : DeepLinkDestination()
    data class LiveRoom(val roomId: String) : DeepLinkDestination()
    data class UserProfile(val userId: String) : DeepLinkDestination()
    data class UsernameProfile(val username: String) : DeepLinkDestination()
    data class IncomingOrActiveCall(
        val callId: String,
        val callTypeWire: String?,
        val callerId: String?,
        val callerName: String?
    ) : DeepLinkDestination()
    data object Verification : DeepLinkDestination()
    data class ForumTopic(val topicId: String?) : DeepLinkDestination()
    data class Letters(val partnerId: String?) : DeepLinkDestination()
    data class Community(val communityId: String?) : DeepLinkDestination()
    data object NotificationCenter : DeepLinkDestination()
    data class ChessChallenge(
        val challengeId: String? = null,
        val challengeCode: String? = null,
        val gameId: String? = null,
        val opponentName: String? = null
    ) : DeepLinkDestination()
}

/**
 * Resolves notification taps and launch/new Intent payloads into explicit in-app destinations.
 */
object NotificationDeepLinkRouter {

    const val EXTRA_ACTIVE_PARTNER_ID = "ACTIVE_PARTNER_ID"
    const val EXTRA_ROOM_ID = "ROOM_ID"
    const val EXTRA_PROFILE_USER_ID = "PROFILE_USER_ID"
    const val EXTRA_FRIEND_REQUEST_USER_ID = "FRIEND_REQUEST_USER_ID"
    const val EXTRA_OPEN_NOTIFICATION_CENTER = "OPEN_NOTIFICATION_CENTER"
    const val EXTRA_CALL_ID = "CALL_ID"
    const val EXTRA_CALL_TYPE = "CALL_TYPE"
    const val EXTRA_CALLER_ID = "CALLER_ID"
    const val EXTRA_CALLER_NAME = "CALLER_NAME"
    const val EXTRA_NOTIFICATION_TYPE = "NOTIFICATION_TYPE"

    fun parseIntent(intent: Intent?, clearConsumedExtras: Boolean = true): List<DeepLinkDestination> {
        if (intent == null) return emptyList()
        val destinations = mutableListOf<DeepLinkDestination>()

        val dataUri = intent.data
        if (dataUri != null && dataUri.scheme == "echotalk" && dataUri.host == "chess") {
            val code = dataUri.getQueryParameter("code")
                ?: ChessOnlineRepository.parseChallengeCodeFromUri(dataUri.toString())
            val gameId = dataUri.getQueryParameter("game_id")
            destinations += DeepLinkDestination.ChessChallenge(challengeCode = code, gameId = gameId)
            if (clearConsumedExtras) intent.data = null
        } else if (dataUri != null && dataUri.scheme == "echotalk" && dataUri.host == "user") {
            val parsedUsername = co.znxdnd.echotalk.ui.screens.profile.ProfileLinkHelper.parseUsername(dataUri.toString())
            if (!parsedUsername.isNullOrBlank()) {
                destinations += DeepLinkDestination.UsernameProfile(parsedUsername)
                if (clearConsumedExtras) intent.data = null
            }
        }

        val extras = intent.extras ?: return destinations

        val chessChallengeId = extras.getString("CHESS_CHALLENGE_ID")
        val chessChallengeCode = extras.getString("CHESS_CHALLENGE_CODE")
        val chessGameId = extras.getString("CHESS_GAME_ID")
        if (!chessChallengeId.isNullOrBlank() || !chessChallengeCode.isNullOrBlank() || !chessGameId.isNullOrBlank()) {
            destinations += DeepLinkDestination.ChessChallenge(
                challengeId = chessChallengeId,
                challengeCode = chessChallengeCode,
                gameId = chessGameId,
                opponentName = extras.getString("CHESS_OPPONENT_NAME")
            )
            if (clearConsumedExtras) {
                intent.removeExtra("CHESS_CHALLENGE_ID")
                intent.removeExtra("CHESS_CHALLENGE_CODE")
                intent.removeExtra("CHESS_GAME_ID")
                intent.removeExtra("CHESS_OPPONENT_NAME")
            }
        }

        val callId = extras.getString(EXTRA_CALL_ID)
        if (!callId.isNullOrBlank()) {
            destinations += DeepLinkDestination.IncomingOrActiveCall(
                callId = callId,
                callTypeWire = extras.getString(EXTRA_CALL_TYPE),
                callerId = extras.getString(EXTRA_CALLER_ID),
                callerName = extras.getString(EXTRA_CALLER_NAME)
            )
            if (clearConsumedExtras) intent.removeExtra(EXTRA_CALL_ID)
        }

        val partnerId = extras.getString(EXTRA_ACTIVE_PARTNER_ID)
        if (!partnerId.isNullOrBlank()) {
            val notifType = extras.getString(EXTRA_NOTIFICATION_TYPE)
            if (notifType == "friend_request") {
                destinations += DeepLinkDestination.FriendRequest(partnerId)
            } else {
                destinations += DeepLinkDestination.DirectMessage(partnerId)
            }
            if (clearConsumedExtras) intent.removeExtra(EXTRA_ACTIVE_PARTNER_ID)
        }

        val friendReqUserId = extras.getString(EXTRA_FRIEND_REQUEST_USER_ID)
        if (!friendReqUserId.isNullOrBlank()) {
            destinations += DeepLinkDestination.FriendRequest(friendReqUserId)
            if (clearConsumedExtras) intent.removeExtra(EXTRA_FRIEND_REQUEST_USER_ID)
        }

        val roomId = extras.getString(EXTRA_ROOM_ID)
        if (!roomId.isNullOrBlank()) {
            destinations += DeepLinkDestination.LiveRoom(roomId)
            if (clearConsumedExtras) intent.removeExtra(EXTRA_ROOM_ID)
        }

        val profileUserId = extras.getString(EXTRA_PROFILE_USER_ID)
        if (!profileUserId.isNullOrBlank()) {
            destinations += DeepLinkDestination.UserProfile(profileUserId)
            if (clearConsumedExtras) intent.removeExtra(EXTRA_PROFILE_USER_ID)
        }

        if (extras.getBoolean(EXTRA_OPEN_NOTIFICATION_CENTER, false) ||
            intent.getBooleanExtra(EXTRA_OPEN_NOTIFICATION_CENTER, false)
        ) {
            destinations += DeepLinkDestination.NotificationCenter
            if (clearConsumedExtras) intent.removeExtra(EXTRA_OPEN_NOTIFICATION_CENTER)
        }

        return destinations
    }

    fun fromNotificationRow(row: NotificationRow): DeepLinkDestination {
        val actorOrTarget = (row.actorId?.takeIf { it.isNotBlank() } ?: row.targetId).orEmpty()
        return when (row.category) {
            "message", "message_request" -> {
                if (actorOrTarget.isNotBlank()) DeepLinkDestination.DirectMessage(actorOrTarget)
                else DeepLinkDestination.NotificationCenter
            }
            "friend", "friend_request" -> {
                DeepLinkDestination.FriendRequest(actorOrTarget.ifBlank { null })
            }
            "room" -> {
                val rId = row.targetId?.takeIf { it.isNotBlank() } ?: actorOrTarget
                if (rId.isNotBlank()) DeepLinkDestination.LiveRoom(rId)
                else DeepLinkDestination.NotificationCenter
            }
            "profile" -> {
                if (actorOrTarget.isNotBlank()) DeepLinkDestination.UserProfile(actorOrTarget)
                else DeepLinkDestination.NotificationCenter
            }
            "call" -> {
                if (actorOrTarget.isNotBlank()) {
                    DeepLinkDestination.IncomingOrActiveCall(
                        callId = row.targetId?.takeIf { it.isNotBlank() } ?: actorOrTarget,
                        callTypeWire = "audio",
                        callerId = actorOrTarget,
                        callerName = row.actorName
                    )
                } else DeepLinkDestination.NotificationCenter
            }
            "verification" -> DeepLinkDestination.Verification
            "forum" -> DeepLinkDestination.ForumTopic(row.targetId)
            "letter" -> DeepLinkDestination.Letters(row.targetId ?: row.actorId)
            "community" -> DeepLinkDestination.Community(row.targetId)
            else -> DeepLinkDestination.NotificationCenter
        }
    }
}
