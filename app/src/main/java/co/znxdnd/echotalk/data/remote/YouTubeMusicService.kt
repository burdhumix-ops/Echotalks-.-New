package co.znxdnd.echotalk.data.remote

import android.util.Log
import co.znxdnd.echotalk.BuildConfig
import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.data.model.MusicTrackCodec
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

sealed class MusicSearchResult {
    data class Success(
        val tracks: List<MusicTrack>,
        val isFallback: Boolean = false
    ) : MusicSearchResult()

    data class Error(
        val message: String,
        val fallbackTracks: List<MusicTrack> = emptyList()
    ) : MusicSearchResult()
}

data class MusicCategory(
    val id: String,
    val label: String,
    val searchQuery: String
)

/**
 * YouTubeMusicService:
 * Queries YouTube Music's live public InnerTube web catalog (`music.youtube.com/youtubei/v1/search`)
 * and resolves pasted YouTube / YouTube Music track URLs via oEmbed, with curated real-videoId
 * fallback tracks so search, previewing, and sharing remain reliable offline or online.
 */
class YouTubeMusicService(
    private val httpClient: OkHttpClient = defaultHttpClient
) {
    companion object {
        private const val TAG = "YouTubeMusicService"
        private const val YTM_SEARCH_URL = "https://music.youtube.com/youtubei/v1/search?alt=json"
        private const val SONGS_FILTER_PARAMS = "EgWKAQIIAWoKEAMQBBAJEAoQBQ%3D%3D"
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

        private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
        private val durationRegex = Regex("""^\d{1,2}(:\d{2}){1,2}$""")
        private val videoIdRegex = Regex("""^[A-Za-z0-9_-]{11}$""")

        private val parserJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        private val defaultHttpClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .writeTimeout(8, TimeUnit.SECONDS)
                .build()
        }

        @Volatile
        private var instance: YouTubeMusicService? = null

        fun getInstance(): YouTubeMusicService {
            return instance ?: synchronized(this) {
                instance ?: YouTubeMusicService().also { instance = it }
            }
        }

        val quickCategories: List<MusicCategory> = listOf(
            MusicCategory("trending", "Trending", "top music hits 2025"),
            MusicCategory("lofi", "Chill & Lofi", "lofi hip hop chill beats"),
            MusicCategory("synth", "Night Drive", "synthwave retrowave chill"),
            MusicCategory("pop", "Pop", "pop radio hits"),
            MusicCategory("rnb", "R&B", "chill rnb soul music"),
            MusicCategory("acoustic", "Acoustic", "acoustic chill guitar session")
        )

        /**
         * Curated fallback tracks backed by real, embeddable 11-char YouTube video IDs
         * so playback works cleanly even when InnerTube search is unreachable.
         */
        val curatedTracks: List<MusicTrack> = listOf(
            MusicTrack(
                videoId = "jfKfPfyJRdk",
                title = "lofi hip hop radio - beats to relax/study to",
                artist = "Lofi Girl",
                album = "Lofi Chill",
                thumbnailUrl = "https://i.ytimg.com/vi/jfKfPfyJRdk/hqdefault.jpg",
                durationSeconds = 215
            ),
            MusicTrack(
                videoId = "4xDzrJKXOOY",
                title = "synthwave radio - chill synth / retro beats",
                artist = "Lofi Girl Synthwave",
                album = "Night Drive",
                thumbnailUrl = "https://i.ytimg.com/vi/4xDzrJKXOOY/hqdefault.jpg",
                durationSeconds = 240
            ),
            MusicTrack(
                videoId = "5yx6BWlEVcY",
                title = "Chillhop Radio - jazzy & lofi hip hop beats",
                artist = "Chillhop Music",
                album = "Chill & Lofi",
                thumbnailUrl = "https://i.ytimg.com/vi/5yx6BWlEVcY/hqdefault.jpg",
                durationSeconds = 198
            ),
            MusicTrack(
                videoId = "7NOSDKb0HlU",
                title = "Rainy Evening Coffee Shop Jazz",
                artist = "Cafe Music BGM",
                album = "Acoustic",
                thumbnailUrl = "https://i.ytimg.com/vi/7NOSDKb0HlU/hqdefault.jpg",
                durationSeconds = 228
            ),
            MusicTrack(
                videoId = "n61ULEU7CO0",
                title = "Best of Lofi Hip Hop Mix",
                artist = "Lofi Records",
                album = "Chill & Lofi",
                thumbnailUrl = "https://i.ytimg.com/vi/n61ULEU7CO0/hqdefault.jpg",
                durationSeconds = 264
            ),
            MusicTrack(
                videoId = "MVPTGNGiI-4",
                title = "Midnight City Synthwave Drive",
                artist = "Synthwave Collective",
                album = "Night Drive",
                thumbnailUrl = "https://i.ytimg.com/vi/MVPTGNGiI-4/hqdefault.jpg",
                durationSeconds = 204
            ),
            MusicTrack(
                videoId = "K4DyBUG242c",
                title = "Cartoon, Jéja - On & On (feat. Daniel Levi)",
                artist = "NCS",
                album = "Pop",
                thumbnailUrl = "https://i.ytimg.com/vi/K4DyBUG242c/hqdefault.jpg",
                durationSeconds = 208
            ),
            MusicTrack(
                videoId = "bM7SZ5SBzyY",
                title = "Alan Walker - Fade",
                artist = "NCS",
                album = "Trending",
                thumbnailUrl = "https://i.ytimg.com/vi/bM7SZ5SBzyY/hqdefault.jpg",
                durationSeconds = 260
            )
        )

        fun extractVideoIdFromUrl(input: String): String? {
            val trimmed = input.trim()
            if (!trimmed.contains("youtube.com", ignoreCase = true) &&
                !trimmed.contains("youtu.be", ignoreCase = true)
            ) {
                return null
            }

            // Match v=VIDEO_ID
            Regex("""[?&]v=([A-Za-z0-9_-]{11})""").find(trimmed)?.groupValues?.getOrNull(1)?.let {
                return it
            }
            // Match youtu.be/VIDEO_ID or /shorts/VIDEO_ID or /embed/VIDEO_ID
            Regex("""(?:youtu\.be/|youtube\.com/(?:shorts/|embed/|live/))([A-Za-z0-9_-]{11})""")
                .find(trimmed)
                ?.groupValues
                ?.getOrNull(1)
                ?.let { return it }
            return null
        }

        fun parseInnerTubeSearchResponse(rawJson: String): List<MusicTrack> {
            val root = runCatching { parserJson.parseToJsonElement(rawJson) }.getOrNull()
                ?: return emptyList()
            val results = mutableListOf<MusicTrack>()
            val seenIds = mutableSetOf<String>()

            fun walk(element: JsonElement) {
                when (element) {
                    is JsonObject -> {
                        val musicRenderer = element["musicResponsiveListItemRenderer"] as? JsonObject
                        if (musicRenderer != null) {
                            parseMusicResponsiveRenderer(musicRenderer)?.let { track ->
                                if (seenIds.add(track.videoId)) {
                                    results.add(track)
                                }
                            }
                        }
                        val videoRenderer = element["videoRenderer"] as? JsonObject
                        if (videoRenderer != null) {
                            parseVideoRenderer(videoRenderer)?.let { track ->
                                if (seenIds.add(track.videoId)) {
                                    results.add(track)
                                }
                            }
                        }
                        element.values.forEach { child -> walk(child) }
                    }
                    is JsonArray -> element.forEach { child -> walk(child) }
                    else -> Unit
                }
            }

            walk(root)
            return results
        }

        private fun parseMusicResponsiveRenderer(renderer: JsonObject): MusicTrack? {
            val videoId = extractVideoIdFromRenderer(renderer) ?: return null
            if (!videoIdRegex.matches(videoId)) return null

            val flexColumns = renderer["flexColumns"] as? JsonArray ?: return null
            val title = flexColumns.getOrNull(0)
                ?.let { extractRunsText(it) }
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: return null

            val metaRuns = flexColumns.getOrNull(1)
                ?.let { extractRunsList(it) }
                .orEmpty()

            var durationSeconds = 180
            val textParts = mutableListOf<String>()
            metaRuns.forEach { token ->
                val clean = token.trim()
                when {
                    clean.isEmpty() || clean == "•" || clean == "·" || clean == "&" -> Unit
                    durationRegex.matches(clean) -> {
                        durationSeconds = MusicTrackCodec.parseDurationSeconds(clean)
                    }
                    clean.equals("Song", ignoreCase = true) ||
                        clean.equals("Video", ignoreCase = true) ||
                        clean.endsWith("plays", ignoreCase = true) ||
                        clean.endsWith("views", ignoreCase = true) -> Unit
                    else -> textParts.add(clean)
                }
            }

            val artist = textParts.firstOrNull()?.takeIf { it.isNotBlank() } ?: "YouTube Music"
            val album = textParts.drop(1).firstOrNull()?.takeIf { it.isNotBlank() }
            val thumb = extractBestThumbnail(renderer["thumbnail"])
                ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

            return MusicTrack(
                videoId = videoId,
                title = title,
                artist = artist,
                thumbnailUrl = thumb,
                durationSeconds = durationSeconds,
                sourcePlatform = "YouTube Music",
                album = album
            )
        }

        private fun parseVideoRenderer(renderer: JsonObject): MusicTrack? {
            val videoId = renderer["videoId"]?.jsonPrimitive?.contentOrNull?.trim() ?: return null
            if (!videoIdRegex.matches(videoId)) return null
            val title = extractRunsText(renderer["title"])?.trim()?.takeIf { it.isNotBlank() } ?: return null
            val artist = extractRunsText(renderer["ownerText"])?.trim()
                ?: extractRunsText(renderer["longBylineText"])?.trim()
                ?: "YouTube Music"
            val durationText = renderer["lengthText"]?.jsonObject?.get("simpleText")?.jsonPrimitive?.contentOrNull
                ?: extractRunsText(renderer["lengthText"])
            val durationSeconds = MusicTrackCodec.parseDurationSeconds(durationText)
            val thumb = extractBestThumbnail(renderer["thumbnail"])
                ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
            return MusicTrack(
                videoId = videoId,
                title = title,
                artist = artist,
                thumbnailUrl = thumb,
                durationSeconds = durationSeconds,
                sourcePlatform = "YouTube Music"
            )
        }

        private fun extractVideoIdFromRenderer(renderer: JsonObject): String? {
            // 1) playlistItemData.videoId
            (renderer["playlistItemData"] as? JsonObject)
                ?.get("videoId")
                ?.jsonPrimitive
                ?.contentOrNull
                ?.takeIf { it.isNotBlank() }
                ?.let { return it }

            // 2) Walk for any watchEndpoint.videoId
            var found: String? = null
            fun findWatchId(el: JsonElement) {
                if (found != null) return
                when (el) {
                    is JsonObject -> {
                        val watch = el["watchEndpoint"] as? JsonObject
                        val vid = watch?.get("videoId")?.jsonPrimitive?.contentOrNull
                        if (!vid.isNullOrBlank()) {
                            found = vid
                            return
                        }
                        el.values.forEach { findWatchId(it) }
                    }
                    is JsonArray -> el.forEach { findWatchId(it) }
                    else -> Unit
                }
            }
            findWatchId(renderer)
            return found
        }

        private fun extractRunsList(element: JsonElement?): List<String> {
            if (element == null) return emptyList()
            val out = mutableListOf<String>()
            fun collect(el: JsonElement) {
                when (el) {
                    is JsonObject -> {
                        val runs = el["runs"] as? JsonArray
                        if (runs != null) {
                            runs.forEach { run ->
                                val t = (run as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull
                                if (!t.isNullOrEmpty()) out.add(t)
                            }
                            return
                        }
                        el.values.forEach { collect(it) }
                    }
                    is JsonArray -> el.forEach { collect(it) }
                    else -> Unit
                }
            }
            collect(element)
            return out
        }

        private fun extractRunsText(element: JsonElement?): String? {
            val parts = extractRunsList(element)
            if (parts.isEmpty()) return null
            return parts.joinToString("").trim().takeIf { it.isNotBlank() }
        }

        private fun extractBestThumbnail(element: JsonElement?): String? {
            if (element == null) return null
            var bestUrl: String? = null
            fun walk(el: JsonElement) {
                when (el) {
                    is JsonObject -> {
                        val thumbs = el["thumbnails"] as? JsonArray
                        if (thumbs != null && thumbs.isNotEmpty()) {
                            val candidate = (thumbs.last() as? JsonObject)
                                ?.get("url")
                                ?.jsonPrimitive
                                ?.contentOrNull
                            if (!candidate.isNullOrBlank()) {
                                bestUrl = if (candidate.startsWith("//")) "https:$candidate" else candidate
                            }
                        }
                        el.values.forEach { walk(it) }
                    }
                    is JsonArray -> el.forEach { walk(it) }
                    else -> Unit
                }
            }
            walk(element)
            return bestUrl
        }
    }

    suspend fun searchTracks(query: String): MusicSearchResult = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isBlank()) {
            return@withContext getTrendingTracks()
        }

        // Check if user pasted a direct YouTube / YouTube Music link
        val directId = extractVideoIdFromUrl(clean)
        if (directId != null) {
            return@withContext resolveTrackByVideoId(directId)
        }

        return@withContext runCatching {
            val songsTracks = executeInnerTubeSearch(clean, SONGS_FILTER_PARAMS)
            val resolved = if (songsTracks.isNotEmpty()) {
                songsTracks
            } else {
                executeInnerTubeSearch(clean, null)
            }
            if (resolved.isNotEmpty()) {
                MusicSearchResult.Success(resolved.take(25), isFallback = false)
            } else {
                val localMatches = filterCuratedTracks(clean)
                MusicSearchResult.Success(localMatches, isFallback = true)
            }
        }.getOrElse { err ->
            Log.w(TAG, "InnerTube search failed: ${err.message}")
            val localMatches = filterCuratedTracks(clean)
            MusicSearchResult.Error(
                message = "Could not reach YouTube Music catalog. Showing curated tracks.",
                fallbackTracks = localMatches
            )
        }
    }

    suspend fun getTrendingTracks(categoryId: String = "trending"): MusicSearchResult = withContext(Dispatchers.IO) {
        val category = quickCategories.firstOrNull { it.id == categoryId } ?: quickCategories.first()
        val curatedForCategory = curatedForCategory(category)
        return@withContext runCatching {
            val remote = executeInnerTubeSearch(category.searchQuery, SONGS_FILTER_PARAMS)
            if (remote.isNotEmpty()) {
                MusicSearchResult.Success(remote.take(20), isFallback = false)
            } else {
                MusicSearchResult.Success(curatedForCategory, isFallback = true)
            }
        }.getOrElse { err ->
            if (BuildConfig.DEBUG) {
                Log.d(TAG, "Trending fallback for ${category.id}: ${err.message}")
            }
            MusicSearchResult.Success(curatedForCategory, isFallback = true)
        }
    }

    suspend fun resolveTrackByVideoId(videoId: String): MusicSearchResult = withContext(Dispatchers.IO) {
        val cleanId = videoId.trim()
        if (!videoIdRegex.matches(cleanId)) {
            return@withContext MusicSearchResult.Error("Invalid YouTube link", curatedTracks)
        }
        return@withContext runCatching {
            val oembedUrl = "https://www.youtube.com/oembed?url=https://www.youtube.com/watch?v=$cleanId&format=json"
            val req = Request.Builder()
                .url(oembedUrl)
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("oEmbed HTTP ${resp.code}")
                }
                val body = resp.body?.string().orEmpty()
                val obj = parserJson.parseToJsonElement(body).jsonObject
                val title = obj["title"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                    ?: "YouTube Music Track"
                val author = obj["author_name"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                    ?: "YouTube Music"
                val thumb = obj["thumbnail_url"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                    ?: "https://i.ytimg.com/vi/$cleanId/hqdefault.jpg"
                MusicSearchResult.Success(
                    tracks = listOf(
                        MusicTrack(
                            videoId = cleanId,
                            title = title,
                            artist = author,
                            thumbnailUrl = thumb,
                            durationSeconds = 210,
                            sourcePlatform = "YouTube Music"
                        )
                    ),
                    isFallback = false
                )
            }
        }.getOrElse {
            MusicSearchResult.Success(
                tracks = listOf(
                    MusicTrack(
                        videoId = cleanId,
                        title = "YouTube Track ($cleanId)",
                        artist = "YouTube Music",
                        thumbnailUrl = "https://i.ytimg.com/vi/$cleanId/hqdefault.jpg",
                        durationSeconds = 210,
                        sourcePlatform = "YouTube Music"
                    )
                ),
                isFallback = true
            )
        }
    }

    private fun executeInnerTubeSearch(query: String, params: String?): List<MusicTrack> {
        val payload = buildJsonObject {
            putJsonObject("context") {
                putJsonObject("client") {
                    put("clientName", "WEB_REMIX")
                    put("clientVersion", "1.20240724.00.00")
                    put("hl", "en")
                    put("gl", "US")
                }
            }
            put("query", query)
            if (!params.isNullOrBlank()) {
                put("params", params)
            }
        }.toString()

        val req = Request.Builder()
            .url(YTM_SEARCH_URL)
            .header("User-Agent", USER_AGENT)
            .header("Origin", "https://music.youtube.com")
            .header("Referer", "https://music.youtube.com/")
            .header("Accept-Language", "en-US,en;q=0.9")
            .post(payload.toRequestBody(jsonMediaType))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("InnerTube HTTP ${resp.code}")
            }
            val body = resp.body?.string().orEmpty()
            return parseInnerTubeSearchResponse(body)
        }
    }

    private fun filterCuratedTracks(query: String): List<MusicTrack> {
        val q = query.lowercase()
        val matches = curatedTracks.filter {
            it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                (it.album?.lowercase()?.contains(q) == true)
        }
        return matches.ifEmpty { curatedTracks }
    }

    private fun curatedForCategory(category: MusicCategory): List<MusicTrack> {
        if (category.id == "trending") return curatedTracks
        val matching = curatedTracks.filter {
            it.album.equals(category.label, ignoreCase = true) ||
                it.title.contains(category.id, ignoreCase = true) ||
                it.artist.contains(category.id, ignoreCase = true)
        }
        return (matching + curatedTracks).distinctBy { it.videoId }
    }
}
