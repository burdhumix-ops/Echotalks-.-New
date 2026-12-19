package co.znxdnd.echotalk.data.albums

object AlbumRules {
    const val MAX_TITLE_LENGTH = 60
    const val MAX_CAPTION_LENGTH = 140
    const val MAX_ALBUMS = 10
    const val MAX_PHOTOS_PER_ALBUM = 30
    const val MAX_IMAGE_LONGEST_SIDE = 1600
    const val MAX_PHOTO_BYTES = 3_000_000L

    val VISIBILITY_OPTIONS: List<Pair<String, String>> = listOf(
        "everyone" to "Everyone",
        "friends" to "Friends",
        "only_me" to "Only me"
    )

    fun canCreateAlbum(currentCount: Int): Boolean = currentCount < MAX_ALBUMS

    fun canAddPhoto(currentCount: Int): Boolean = currentCount < MAX_PHOTOS_PER_ALBUM

    fun isValidTitle(title: String): Boolean {
        val trimmed = title.trim()
        return trimmed.isNotEmpty() && trimmed.length <= MAX_TITLE_LENGTH
    }

    fun isValidCaption(caption: String?): Boolean = (caption?.trim()?.length ?: 0) <= MAX_CAPTION_LENGTH

    fun visibilityLabel(visibility: String): String = when (visibility) {
        "everyone" -> "Everyone"
        "friends" -> "Friends"
        "only_me" -> "Only me"
        else -> "Everyone"
    }
}
