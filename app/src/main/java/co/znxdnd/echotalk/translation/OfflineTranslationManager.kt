package co.znxdnd.echotalk.translation

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

enum class TranslationPackStatus {
    NOT_DOWNLOADED,
    QUEUED,
    DOWNLOADING,
    DOWNLOADED,
    FAILED
}

data class TranslationPackInfo(
    val code: String,
    val displayName: String,
    val status: TranslationPackStatus = TranslationPackStatus.NOT_DOWNLOADED,
    val estimatedSizeMb: Int = 30
)

data class TranslationResult(
    val translatedText: String,
    val usedOfflineEngine: Boolean,
    val sourceLanguage: String,
    val targetLanguage: String
)

/**
 * Offline-first translation coordinator using ML Kit On-Device Translation first
 * with seamless cloud fallback when online and the pack is unavailable.
 */
class OfflineTranslationManager(
    private val context: Context? = null,
    private val offlineTranslator: suspend (String, String, String) -> String? = { text, src, tgt ->
        translateWithMlKit(text, src, tgt)
    },
    private val onlineFallbackTranslator: suspend (String, String) -> String? = { _, _ -> null },
    private val isOnlineProvider: () -> Boolean = { context != null && isNetworkConnected(context) }
) {
    private val _packs = MutableStateFlow(DEFAULT_PACKS)
    val packs: StateFlow<List<TranslationPackInfo>> = _packs.asStateFlow()

    private val _queuedLanguages = MutableStateFlow<List<String>>(emptyList())
    val queuedLanguages: StateFlow<List<String>> = _queuedLanguages.asStateFlow()

    private var lastRequireWifi: Boolean = true
    fun lastQueuedRequiresWifi(): Boolean = lastRequireWifi

    fun queueDefaultPacksOnSignIn(allowMobileData: Boolean = false) {
        val requireWifi = !allowMobileData
        lastRequireWifi = requireWifi
        val codes = DEFAULT_COMMON_CODES
        _queuedLanguages.value = codes
        _packs.update { list ->
            list.map { info ->
                if (info.code in codes && info.status == TranslationPackStatus.NOT_DOWNLOADED) {
                    info.copy(status = TranslationPackStatus.QUEUED)
                } else info
            }
        }
        val conditions = buildConditions(allowMobileData)
        val modelManager = runCatching { RemoteModelManager.getInstance() }.getOrNull() ?: return
        codes.forEach { code ->
            val model = TranslateRemoteModel.Builder(code).build()
            runCatching {
                modelManager.download(model, conditions)
                    .addOnSuccessListener { updatePackStatus(code, TranslationPackStatus.DOWNLOADED) }
                    .addOnFailureListener { updatePackStatus(code, TranslationPackStatus.FAILED) }
            }
        }
    }

    fun downloadPack(code: String, allowMobileData: Boolean = false) {
        lastRequireWifi = !allowMobileData
        updatePackStatus(code, TranslationPackStatus.DOWNLOADING)
        val modelManager = runCatching { RemoteModelManager.getInstance() }.getOrNull()
        if (modelManager == null) {
            updatePackStatus(code, TranslationPackStatus.FAILED)
            return
        }
        val model = TranslateRemoteModel.Builder(code).build()
        runCatching {
            modelManager.download(model, buildConditions(allowMobileData))
                .addOnSuccessListener { updatePackStatus(code, TranslationPackStatus.DOWNLOADED) }
                .addOnFailureListener { updatePackStatus(code, TranslationPackStatus.FAILED) }
        }.onFailure { updatePackStatus(code, TranslationPackStatus.FAILED) }
    }

    fun deletePack(code: String) {
        val modelManager = runCatching { RemoteModelManager.getInstance() }.getOrNull()
        if (modelManager != null) {
            val model = TranslateRemoteModel.Builder(code).build()
            runCatching {
                modelManager.deleteDownloadedModel(model)
                    .addOnSuccessListener { updatePackStatus(code, TranslationPackStatus.NOT_DOWNLOADED) }
            }
        }
        updatePackStatus(code, TranslationPackStatus.NOT_DOWNLOADED)
    }

    fun refreshDownloadedPacks() {
        val modelManager = runCatching { RemoteModelManager.getInstance() }.getOrNull() ?: return
        runCatching {
            modelManager.getDownloadedModels(TranslateRemoteModel::class.java)
                .addOnSuccessListener { models ->
                    val downloaded = models.map { it.language }.toSet()
                    _packs.update { list ->
                        list.map { info ->
                            when {
                                info.code in downloaded -> info.copy(status = TranslationPackStatus.DOWNLOADED)
                                info.status == TranslationPackStatus.DOWNLOADED -> info.copy(status = TranslationPackStatus.NOT_DOWNLOADED)
                                else -> info
                            }
                        }
                    }
                }
        }
    }

    suspend fun translate(
        text: String,
        targetLanguageCode: String = Locale.getDefault().language.ifBlank { "en" },
        sourceLanguageCode: String = "auto",
        onlineFallback: (suspend (String, String) -> String?)? = null
    ): Result<TranslationResult> = withContext(Dispatchers.IO) {
        val clean = text.trim()
        if (clean.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Nothing to translate"))
        val normalizedTarget = normalizeCode(targetLanguageCode) ?: "en"
        val normalizedSource = normalizeCode(sourceLanguageCode) ?: guessSourceCode(clean, normalizedTarget)

        val offlineResult = try {
            offlineTranslator(clean, normalizedSource, normalizedTarget)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) { null }
        if (!offlineResult.isNullOrBlank()) {
            return@withContext Result.success(
                TranslationResult(offlineResult.trim(), true, normalizedSource, normalizedTarget)
            )
        }
        if (!isOnlineProvider()) {
            return@withContext Result.failure(
                IllegalStateException("Download this language pack in Settings to translate offline.")
            )
        }
        val fallbackFn = onlineFallback ?: onlineFallbackTranslator
        val cloudResult = try {
            fallbackFn(clean, normalizedTarget)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) { null }
        if (!cloudResult.isNullOrBlank()) {
            return@withContext Result.success(
                TranslationResult(cloudResult.trim(), false, normalizedSource, normalizedTarget)
            )
        }
        Result.failure(IllegalStateException("Translation unavailable right now."))
    }

    private fun buildConditions(allowMobileData: Boolean): DownloadConditions =
        if (allowMobileData) DownloadConditions.Builder().build()
        else DownloadConditions.Builder().requireWifi().build()

    private fun updatePackStatus(code: String, status: TranslationPackStatus) {
        _packs.update { list -> list.map { if (it.code == code) it.copy(status = status) else it } }
    }

    companion object {
        val DEFAULT_COMMON_CODES = listOf("es", "fr", "de", "hi", "ja")
        val DEFAULT_PACKS = listOf(
            TranslationPackInfo("es", "Spanish"),
            TranslationPackInfo("fr", "French"),
            TranslationPackInfo("de", "German"),
            TranslationPackInfo("hi", "Hindi"),
            TranslationPackInfo("ja", "Japanese")
        )

        @Volatile private var instance: OfflineTranslationManager? = null

        fun getInstance(context: Context): OfflineTranslationManager =
            instance ?: synchronized(this) {
                instance ?: OfflineTranslationManager(context.applicationContext).also { instance = it }
            }

        fun normalizeCode(raw: String?): String? {
            if (raw.isNullOrBlank() || raw.equals("auto", ignoreCase = true)) return null
            val clean = raw.trim().lowercase(Locale.US).substringBefore('-').substringBefore('_')
            return TranslateLanguage.fromLanguageTag(clean) ?: clean.takeIf { it.length == 2 }
        }

        fun guessSourceCode(text: String, targetCode: String): String = when {
            text.any { it in '\u3040'..'\u30FF' || it in '\u4E00'..'\u9FFF' } -> "ja"
            text.any { it in '\u0900'..'\u097F' } -> "hi"
            text.any { it in "ñáéíóú¿¡" } -> "es"
            text.any { it in "çàèêëôœ" } -> "fr"
            text.any { it in "äöüß" } -> "de"
            targetCode == "en" -> "es"
            else -> "en"
        }

        private suspend fun translateWithMlKit(
            text: String,
            sourceCode: String,
            targetCode: String
        ): String? = suspendCancellableCoroutine { cont ->
            val src = TranslateLanguage.fromLanguageTag(sourceCode)
            val tgt = TranslateLanguage.fromLanguageTag(targetCode)
            if (src == null || tgt == null || src == tgt) {
                cont.resume(null)
                return@suspendCancellableCoroutine
            }
            val translator = Translation.getClient(
                TranslatorOptions.Builder().setSourceLanguage(src).setTargetLanguage(tgt).build()
            )
            cont.invokeOnCancellation { runCatching { translator.close() } }
            val modelManager = RemoteModelManager.getInstance()
            val srcModel = TranslateRemoteModel.Builder(src).build()
            val tgtModel = TranslateRemoteModel.Builder(tgt).build()
            modelManager.isModelDownloaded(srcModel).addOnSuccessListener { srcReady ->
                modelManager.isModelDownloaded(tgtModel).addOnSuccessListener { tgtReady ->
                    if (!srcReady || !tgtReady) {
                        translator.close()
                        if (cont.isActive) cont.resume(null)
                        return@addOnSuccessListener
                    }
                    translator.translate(text)
                        .addOnSuccessListener { result ->
                            translator.close()
                            if (cont.isActive) cont.resume(result)
                        }
                        .addOnFailureListener {
                            translator.close()
                            if (cont.isActive) cont.resume(null)
                        }
                }.addOnFailureListener {
                    translator.close()
                    if (cont.isActive) cont.resume(null)
                }
            }.addOnFailureListener {
                translator.close()
                if (cont.isActive) cont.resume(null)
            }
        }

        private fun isNetworkConnected(context: Context): Boolean {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
            val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
    }
}
