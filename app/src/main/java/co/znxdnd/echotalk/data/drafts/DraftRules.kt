package co.znxdnd.echotalk.data.drafts

object DraftRules {
    const val AUTOSAVE_DELAY_MS = 1500L
    const val MAX_KEY_LENGTH = 120

    fun shouldDelete(title: String?, body: String?): Boolean =
        title.isNullOrBlank() && body.isNullOrBlank()

    fun dmKey(conversationId: String): String = "dm:${conversationId.trim()}".take(MAX_KEY_LENGTH)

    fun momentKey(): String = "moment:new"

    fun forumReplyKey(topicId: String): String = "forum:reply:${topicId.trim()}".take(MAX_KEY_LENGTH)

    fun forumTopicKey(): String = "forum:topic:new"

    fun challengeKey(challengeId: String): String = "challenge:${challengeId.trim()}".take(MAX_KEY_LENGTH)
}
