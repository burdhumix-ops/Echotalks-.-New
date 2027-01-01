package co.znxdnd.echotalk.data.chat

import co.znxdnd.echotalk.data.media.MediaImportFormatting
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.ChatRoom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Shared media categorization & filtering rules for the Instagram-style Chat Info Page
 * and Shared Media Gallery.
 *
 * PDF Spec guarantees:
 * - Tabs: Media, Files, Links, Voice, Music, GIFs, Groups in common.
 * - Empty tabs are hidden.
 * - View Once media, deleted messages, and expired messages NEVER appear.
 * - Media is grouped by month (newest first).
 */
enum class SharedTab(val label: String) {
    MEDIA("Media"),
    FILES("Files"),
    LINKS("Links"),
    VOICE("Voice"),
    MUSIC("Music"),
    GIFS("GIFs"),
    GROUPS("Groups in common")
}

data class SharedMonthGroup(
    val monthLabel: String,
    val items: List<ChatMessage>
)

data class SharedMediaBuckets(
    val media: List<ChatMessage> = emptyList(),
    val files: List<ChatMessage> = emptyList(),
    val links: List<ChatMessage> = emptyList(),
    val voice: List<ChatMessage> = emptyList(),
    val music: List<ChatMessage> = emptyList(),
    val gifs: List<ChatMessage> = emptyList(),
    val groupsInCommon: List<ChatRoom> = emptyList()
) {
    fun visibleTabs(): List<SharedTab> = buildList {
        if (media.isNotEmpty()) add(SharedTab.MEDIA)
        if (files.isNotEmpty()) add(SharedTab.FILES)
        if (links.isNotEmpty()) add(SharedTab.LINKS)
        if (voice.isNotEmpty()) add(SharedTab.VOICE)
        if (music.isNotEmpty()) add(SharedTab.MUSIC)
        if (gifs.isNotEmpty()) add(SharedTab.GIFS)
        if (groupsInCommon.isNotEmpty()) add(SharedTab.GROUPS)
    }

    fun mediaGroupedByMonth(locale: Locale = Locale.getDefault()): List<SharedMonthGroup> =
        SharedMediaFilter.groupByMonth(media, locale)
}

object SharedMediaFilter {

    private val urlRegex = Regex("""https?://[^\s<>"')]+""", RegexOption.IGNORE_CASE)

    private val documentExtensions = setOf(
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "zip", "rar", "7z", "json", "xml", "apk"
    )

    fun isEligible(message: ChatMessage, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (message.isDeleted) return false
        if (message.isViewOnce) return false
        if (message.safetyRemoved) return false
        if (message.expiresAtMillis in 1L..nowMillis) return false
        return true
    }

    fun isVideo(message: ChatMessage): Boolean {
        val url = message.mediaUrl.orEmpty()
        return url.isNotBlank() && (
            MediaImportFormatting.isVideoReference(url) ||
                message.mimeType?.startsWith("video/", ignoreCase = true) == true
            )
    }

    fun isGif(message: ChatMessage): Boolean {
        val url = message.mediaUrl.orEmpty().lowercase()
        return message.isGif || url.endsWith(".gif") || url.contains(".gif?")
    }

    fun isFile(message: ChatMessage): Boolean {
        if (!message.fileName.isNullOrBlank()) return true
        val mime = message.mimeType.orEmpty().lowercase()
        if (mime.startsWith("application/") || mime.startsWith("text/")) return true
        val url = message.mediaUrl.orEmpty().substringBefore('?').lowercase()
        val ext = url.substringAfterLast('.', "")
        return url.isNotBlank() && ext in documentExtensions
    }

    fun isPhotoOrVideo(message: ChatMessage): Boolean {
        if (message.isSticker || message.isAudio || message.isMusic || isGif(message) || isFile(message)) return false
        val url = message.mediaUrl.orEmpty()
        return url.isNotBlank() || message.isDoodle
    }

    fun extractLinks(text: String): List<String> =
        urlRegex.findAll(text).map { it.value.trimEnd('.', ',', ';', '!') }.distinct().toList()

    fun categorize(
        messages: List<ChatMessage>,
        allRooms: List<ChatRoom> = emptyList(),
        currentUserName: String = "",
        partnerName: String = "",
        partnerId: String = "",
        nowMillis: Long = System.currentTimeMillis()
    ): SharedMediaBuckets {
        val eligible = messages
            .filter { isEligible(it, nowMillis) }
            .sortedByDescending { it.timestampMillis }

        val media = mutableListOf<ChatMessage>()
        val files = mutableListOf<ChatMessage>()
        val links = mutableListOf<ChatMessage>()
        val voice = mutableListOf<ChatMessage>()
        val music = mutableListOf<ChatMessage>()
        val gifs = mutableListOf<ChatMessage>()

        eligible.forEach { msg ->
            when {
                isGif(msg) -> gifs.add(msg)
                msg.isMusic -> music.add(msg)
                msg.isAudio -> voice.add(msg)
                isFile(msg) -> files.add(msg)
                isPhotoOrVideo(msg) -> media.add(msg)
            }
            if (extractLinks(msg.text).isNotEmpty()) {
                links.add(msg)
            }
        }

        val groupsInCommon = allRooms.filter { room ->
            val hasPartner = (partnerName.isNotBlank() && room.participants.any { it.equals(partnerName, ignoreCase = true) }) ||
                (partnerId.isNotBlank() && room.participants.contains(partnerId))
            val hasMe = currentUserName.isBlank() || room.participants.any { it.equals(currentUserName, ignoreCase = true) }
            hasPartner && hasMe
        }

        return SharedMediaBuckets(
            media = media,
            files = files,
            links = links,
            voice = voice,
            music = music,
            gifs = gifs,
            groupsInCommon = groupsInCommon
        )
    }

    fun groupByMonth(items: List<ChatMessage>, locale: Locale = Locale.getDefault()): List<SharedMonthGroup> {
        if (items.isEmpty()) return emptyList()
        val formatter = SimpleDateFormat("MMMM yyyy", locale)
        val grouped = LinkedHashMap<String, MutableList<ChatMessage>>()
        items.sortedByDescending { it.timestampMillis }.forEach { msg ->
            val label = if (msg.timestampMillis > 0L) {
                formatter.format(Date(msg.timestampMillis))
            } else {
                "Earlier"
            }
            grouped.getOrPut(label) { mutableListOf() }.add(msg)
        }
        return grouped.entries.map { SharedMonthGroup(it.key, it.value) }
    }
}
