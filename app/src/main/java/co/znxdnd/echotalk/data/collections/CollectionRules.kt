package co.znxdnd.echotalk.data.collections

object CollectionRules {
    const val MAX_NOTE_LENGTH = 140
    const val MAX_NAME_LENGTH = 60
    const val MAX_COLLECTIONS = 50
    const val MAX_ITEMS_PER_COLLECTION = 500

    val KIND_LABELS: Map<String, String> = mapOf(
        "forum_topic" to "Discussion",
        "letter" to "Letter",
        "moment" to "Moment",
        "profile" to "Person",
        "community" to "Community",
        "event" to "Event",
        "room" to "Voice room"
    )

    fun labelForKind(kind: String): String = KIND_LABELS[kind] ?: "Saved item"

    fun isValidNote(note: String?): Boolean = (note?.trim()?.length ?: 0) <= MAX_NOTE_LENGTH

    fun isValidName(name: String): Boolean {
        val trimmed = name.trim()
        return trimmed.isNotEmpty() && trimmed.length <= MAX_NAME_LENGTH
    }
}
