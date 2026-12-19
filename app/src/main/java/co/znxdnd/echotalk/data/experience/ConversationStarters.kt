package co.znxdnd.echotalk.data.experience

/**
 * Pure, deterministic, on-device conversation starters built strictly from shared interests.
 * Never reads, stores, or sends any message text.
 */
object ConversationStarters {
    const val MAX_PROMPTS = 3
    const val QUIET_DAYS_THRESHOLD = 3L
    private const val MS_PER_DAY = 86_400_000L

    private val templatesByInterestId: Map<String, String> = mapOf(
        "photography" to "You both enjoy photography. What's a shot you're proud of lately?",
        "music" to "You both enjoy music. What song has stayed with you this week?",
        "books" to "You both enjoy books. What are you reading or thinking about right now?",
        "art_design" to "You both enjoy art & design. Seen anything inspiring recently?",
        "languages" to "You both enjoy languages. What new word or phrase caught your ear?",
        "technology" to "You both enjoy technology. What tool or idea feels worth exploring?",
        "films" to "You both enjoy films & entertainment. Watched anything memorable lately?",
        "travel" to "You both enjoy travel & culture. Where would you love to wander next?",
        "gaming" to "You both enjoy gaming. What world have you been spending time in?",
        "education" to "You both enjoy education. Learned something surprising recently?",
        "creative_writing" to "You both enjoy creative writing. Working on any small piece lately?",
        "science" to "You both enjoy science. Heard about a discovery that stuck with you?",
        "lifestyle" to "You both enjoy lifestyle topics. What small routine brings you calm?",
        "fitness" to "You both enjoy fitness & sport. How have you been moving this week?",
        "food" to "You both enjoy food & cooking. Made or tried anything comforting lately?",
        "general" to "You both enjoy easy conversation. How has your week been feeling?"
    )

    fun isChatQuietLongEnough(lastMessageEpochMs: Long?, nowEpochMs: Long): Boolean {
        if (lastMessageEpochMs == null || lastMessageEpochMs <= 0L) return false
        return (nowEpochMs - lastMessageEpochMs) >= QUIET_DAYS_THRESHOLD * MS_PER_DAY
    }

    /**
     * Deterministically generates up to three one-line prompts from shared interest IDs.
     * Same profiles always produce the same prompts in the same order.
     */
    fun generate(
        myInterests: Collection<String>,
        friendInterests: Collection<String>
    ): List<String> {
        val mine = myInterests.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        val theirs = friendInterests.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        val shared = mine.intersect(theirs).sorted()
        if (shared.isEmpty()) return emptyList()

        return shared.take(MAX_PROMPTS).map { id ->
            templatesByInterestId[id] ?: run {
                val label = ExperienceCatalog.interests
                    .firstOrNull { it.id.equals(id, ignoreCase = true) }
                    ?.label
                    ?.lowercase()
                    ?: id.replace('_', ' ')
                "You both enjoy $label. What's something you've liked about it lately?"
            }
        }
    }
}
