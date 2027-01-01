package co.znxdnd.echotalk.data.chat

import co.znxdnd.echotalk.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

/**
 * Supported live GIF providers. Tenor is intentionally NOT supported (shut down June 30, 2026).
 * Results from different providers are never mixed in the same grid.
 * GIPHY API responses are strictly ephemeral in-memory and never persisted to disk.
 */
enum class GifProvider(val id: String, val attributionLabel: String) {
    KLIPY("klipy", "Powered by KLIPY"),
    GIPHY("giphy", "Powered by GIPHY"),
    NONE("none", "")
}

data class GifSearchItem(
    val id: String,
    val title: String,
    val url: String,
    val previewUrl: String,
    val width: Int,
    val height: Int,
    val provider: GifProvider
)

data class GifSearchResult(
    val provider: GifProvider,
    val items: List<GifSearchItem>,
    val errorMessage: String? = null,
    val missingApiKey: Boolean = false
)

object GifSearchService {

    private const val CONNECT_TIMEOUT_MS = 6_000
    private const val READ_TIMEOUT_MS = 8_000
    private const val KLIPY_PER_PAGE = 20
    private const val GIPHY_LIMIT = 24
    private const val MAX_RESPONSE_BYTES = 2 * 1024 * 1024

    @Volatile
    private var ephemeralCustomerId: String = UUID.randomUUID().toString()

    private fun readBuildConfigKey(fieldName: String, defaultPlaceholder: String): String {
        val raw = runCatching {
            val field = BuildConfig::class.java.getDeclaredField(fieldName)
            field.get(null) as? String
        }.getOrNull().orEmpty().trim()
        return if (raw.isBlank() || raw == defaultPlaceholder) "" else raw
    }

    fun klipyApiKey(): String = readBuildConfigKey("KLIPY_API_KEY", "KLIPY_API_KEY_DEFAULT_VALUE")

    fun giphyApiKey(): String = readBuildConfigKey("GIPHY_API_KEY", "GIPHY_API_KEY_DEFAULT_VALUE")

    fun activeProvider(
        klipyKey: String = klipyApiKey(),
        giphyKey: String = giphyApiKey()
    ): GifProvider = when {
        klipyKey.isNotBlank() -> GifProvider.KLIPY
        giphyKey.isNotBlank() -> GifProvider.GIPHY
        else -> GifProvider.NONE
    }

    fun isSafeGifUrl(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        val trimmed = raw.trim()
        return runCatching {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase() ?: return false
            val host = uri.host?.lowercase() ?: return false
            if (scheme != "https") return false
            if (host.contains("tenor.com") || host.contains("tenor.googleapis.com")) return false
            true
        }.getOrDefault(false)
    }

    fun buildKlipyUrl(
        apiKey: String,
        query: String,
        page: Int = 1,
        perPage: Int = KLIPY_PER_PAGE,
        customerId: String = ephemeralCustomerId
    ): String {
        val safeKey = URLEncoder.encode(apiKey.trim(), "UTF-8")
        val safeCustomer = URLEncoder.encode(customerId.trim().ifBlank { "echotalk" }, "UTF-8")
        val cleanQuery = query.trim()
        val safePage = page.coerceAtLeast(1)
        val safePerPage = perPage.coerceIn(1, 50)
        return if (cleanQuery.isEmpty()) {
            "https://api.klipy.com/api/v1/$safeKey/gifs/trending?page=$safePage&per_page=$safePerPage&customer_id=$safeCustomer"
        } else {
            val encodedQ = URLEncoder.encode(cleanQuery, "UTF-8")
            "https://api.klipy.com/api/v1/$safeKey/gifs/search?q=$encodedQ&page=$safePage&per_page=$safePerPage&customer_id=$safeCustomer"
        }
    }

    fun buildGiphyUrl(
        apiKey: String,
        query: String,
        offset: Int = 0,
        limit: Int = GIPHY_LIMIT
    ): String {
        val safeKey = URLEncoder.encode(apiKey.trim(), "UTF-8")
        val cleanQuery = query.trim()
        val safeOffset = offset.coerceAtLeast(0)
        val safeLimit = limit.coerceIn(1, 50)
        return if (cleanQuery.isEmpty()) {
            "https://api.giphy.com/v1/gifs/trending?api_key=$safeKey&limit=$safeLimit&offset=$safeOffset&rating=pg-13"
        } else {
            val encodedQ = URLEncoder.encode(cleanQuery, "UTF-8")
            "https://api.giphy.com/v1/gifs/search?api_key=$safeKey&q=$encodedQ&limit=$safeLimit&offset=$safeOffset&rating=pg-13"
        }
    }

    internal fun classifyHttpError(code: Int, provider: GifProvider): String {
        val label = when (provider) {
            GifProvider.KLIPY -> "KLIPY"
            GifProvider.GIPHY -> "GIPHY"
            GifProvider.NONE -> "GIF service"
        }
        return when (code) {
            401, 403 -> "$label rejected the API key. Check your key in Secrets and try again."
            429 -> "$label rate limit reached. Wait a moment and tap Retry."
            in 500..599 -> "$label is temporarily unavailable ($code). Tap Retry in a moment."
            else -> "$label returned an unexpected error (HTTP $code)."
        }
    }

    private fun classifyException(e: Exception): String = when (e) {
        is java.net.SocketTimeoutException -> "GIF search timed out. Check your connection and tap Retry."
        is java.net.UnknownHostException -> "You appear to be offline. Saved GIFs are still available."
        is org.json.JSONException -> "Received an invalid response from the GIF service. Tap Retry."
        else -> e.message?.takeIf { it.isNotBlank() } ?: "Could not load GIFs."
    }

    suspend fun searchOrTrending(query: String): GifSearchResult {
        val klipyKey = klipyApiKey()
        val giphyKey = giphyApiKey()
        val provider = activeProvider(klipyKey, giphyKey)
        if (provider == GifProvider.NONE) {
            return GifSearchResult(
                provider = GifProvider.NONE,
                items = emptyList(),
                missingApiKey = true,
                errorMessage = "Add KLIPY_API_KEY or GIPHY_API_KEY in Secrets to browse live GIFs."
            )
        }
        return withContext(Dispatchers.IO) {
            try {
                val url = when (provider) {
                    GifProvider.KLIPY -> buildKlipyUrl(klipyKey, query)
                    GifProvider.GIPHY -> buildGiphyUrl(giphyKey, query)
                    GifProvider.NONE -> return@withContext GifSearchResult(GifProvider.NONE, emptyList(), missingApiKey = true)
                }
                val body = fetchJson(url, provider)
                // Validate JSON structure so HTML error pages / proxies surface an error instead of "No GIFs found"
                if (body.isNotBlank()) {
                    JSONObject(body)
                }
                val items = when (provider) {
                    GifProvider.KLIPY -> parseKlipyResponse(body)
                    GifProvider.GIPHY -> parseGiphyResponse(body)
                    GifProvider.NONE -> emptyList()
                }
                GifSearchResult(provider = provider, items = items)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                GifSearchResult(
                    provider = provider,
                    items = emptyList(),
                    errorMessage = classifyException(e)
                )
            }
        }
    }

    private fun fetchJson(endpoint: String, provider: GifProvider): String {
        val uri = URI(endpoint)
        require(uri.scheme.equals("https", ignoreCase = true)) { "Only HTTPS GIF endpoints are allowed." }
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                runCatching { conn.errorStream?.close() }
                throw IllegalStateException(classifyHttpError(code, provider))
            }
            val stream = conn.inputStream
            val bytes = stream?.use { input ->
                val buffer = ByteArray(8192)
                val out = java.io.ByteArrayOutputStream()
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_RESPONSE_BYTES) {
                        throw IllegalStateException("GIF response exceeded safe size limit.")
                    }
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            } ?: ByteArray(0)
            String(bytes, Charsets.UTF_8)
        } finally {
            conn.disconnect()
        }
    }

    internal fun parseKlipyResponse(rawJson: String): List<GifSearchItem> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val root = JSONObject(rawJson)
            val dataObj = root.optJSONObject("data")
            val array: JSONArray = dataObj?.optJSONArray("data")
                ?: root.optJSONArray("data")
                ?: return emptyList()
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val id = item.optString("id").ifBlank { item.optString("slug") }
                    val title = item.optString("title").ifBlank { item.optString("slug") }.ifBlank { "GIF" }
                    val fileObj = item.optJSONObject("file")
                    val hdObj = fileObj?.optJSONObject("hd")?.optJSONObject("gif")
                        ?: fileObj?.optJSONObject("md")?.optJSONObject("gif")
                    val smObj = fileObj?.optJSONObject("sm")?.optJSONObject("gif")
                        ?: fileObj?.optJSONObject("xs")?.optJSONObject("gif")
                        ?: hdObj
                    val fullUrl = hdObj?.optString("url").orEmpty().ifBlank { item.optString("url") }
                    val previewUrl = smObj?.optString("url").orEmpty().ifBlank { fullUrl }
                    if (id.isBlank() || !isSafeGifUrl(fullUrl)) continue
                    val safePreview = if (isSafeGifUrl(previewUrl)) previewUrl else fullUrl
                    add(
                        GifSearchItem(
                            id = "klipy_$id",
                            title = title,
                            url = fullUrl,
                            previewUrl = safePreview,
                            width = (smObj?.optInt("width", 200) ?: 200).coerceAtLeast(1),
                            height = (smObj?.optInt("height", 200) ?: 200).coerceAtLeast(1),
                            provider = GifProvider.KLIPY
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    internal fun parseGiphyResponse(rawJson: String): List<GifSearchItem> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val root = JSONObject(rawJson)
            val array = root.optJSONArray("data") ?: return emptyList()
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val id = item.optString("id")
                    val title = item.optString("title").ifBlank { "GIF" }
                    val images = item.optJSONObject("images") ?: continue
                    val original = images.optJSONObject("original")
                    val preview = images.optJSONObject("fixed_width_small")
                        ?: images.optJSONObject("fixed_width")
                        ?: original
                    val fullUrl = original?.optString("url").orEmpty()
                    val previewUrl = preview?.optString("url").orEmpty().ifBlank { fullUrl }
                    if (id.isBlank() || !isSafeGifUrl(fullUrl)) continue
                    val safePreview = if (isSafeGifUrl(previewUrl)) previewUrl else fullUrl
                    add(
                        GifSearchItem(
                            id = "giphy_$id",
                            title = title,
                            url = fullUrl,
                            previewUrl = safePreview,
                            width = (preview?.optString("width")?.toIntOrNull() ?: 200).coerceAtLeast(1),
                            height = (preview?.optString("height")?.toIntOrNull() ?: 200).coerceAtLeast(1),
                            provider = GifProvider.GIPHY
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
