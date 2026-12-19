package co.znxdnd.echotalk.data.media

import android.content.Context
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import java.io.File
import java.util.UUID

data class MediaBatchSendResult(
    val sentCount: Int,
    val failedCount: Int,
    val firstError: String?
)

object MediaBatchSender {

    suspend fun sendStagedBatch(
        context: Context,
        coordinator: MediaImportCoordinator,
        repository: EchoTalkRepository,
        sourceKind: String,
        partnerId: String? = null,
        roomId: String? = null,
        fallbackCaptionText: String = "",
        replyTo: ChatMessage? = null
    ): MediaBatchSendResult {
        val snapshot = coordinator.state.value
        val readyItems = snapshot.items.filter { it.status is MediaPrepStatus.Ready }
        if (readyItems.isEmpty()) {
            return MediaBatchSendResult(0, snapshot.items.size, "No ready media items to send.")
        }

        coordinator.setSendingBatch(sending = true, progress = 0.05f, error = null)
        val captionBase = snapshot.batchCaption.ifBlank { fallbackCaptionText }.trim()
        var sentCount = 0
        var failedCount = 0
        var firstError: String? = null
        val sentIds = mutableListOf<String>()

        readyItems.forEachIndexed { index, item ->
            val ready = item.status as? MediaPrepStatus.Ready ?: return@forEachIndexed
            val isFirstItem = index == 0
            val defaultLabel = when (item.kind) {
                MediaKind.VIDEO -> if (item.isViewOnce) "View-Once Video" else "Video"
                MediaKind.IMAGE -> if (item.isViewOnce) "View-Once Photo" else "Photo"
            }
            val itemText = if (isFirstItem && captionBase.isNotBlank()) captionBase else defaultLabel

            val sendStepResult: Result<Boolean> = when (item.kind) {
                MediaKind.IMAGE -> {
                    val intake = repository.uploadChatImageWithSafetyIntake(
                        context = context,
                        localPathOrUri = ready.preparedFile.absolutePath,
                        sourceKind = sourceKind,
                        partnerId = partnerId,
                        roomId = roomId
                    )
                    intake.fold(
                        onSuccess = { res ->
                            if (res.blocked) {
                                Result.failure(IllegalStateException(res.message ?: "Delivery blocked due to safety policy."))
                            } else {
                                val resolvedUrl = persistLocalCopyIfNeeded(context, res.mediaUrl, ready.preparedFile, "img", "jpg")
                                dispatchMessage(
                                    repository = repository,
                                    sourceKind = sourceKind,
                                    partnerId = partnerId,
                                    roomId = roomId,
                                    text = itemText,
                                    mediaUrl = resolvedUrl,
                                    isViewOnce = item.isViewOnce,
                                    safetyCaseId = res.caseId,
                                    safetyBlurred = res.blurred,
                                    replyTo = if (isFirstItem) replyTo else null
                                )
                            }
                        },
                        onFailure = { Result.failure(it) }
                    )
                }

                MediaKind.VIDEO -> {
                    val uploaded = repository.uploadChatVideoFile(ready.preparedFile.absolutePath)
                    uploaded.fold(
                        onSuccess = { remoteOrLocalUrl ->
                            val resolvedUrl = persistLocalCopyIfNeeded(context, remoteOrLocalUrl, ready.preparedFile, "vid", "mp4")
                            dispatchMessage(
                                repository = repository,
                                sourceKind = sourceKind,
                                partnerId = partnerId,
                                roomId = roomId,
                                text = itemText,
                                mediaUrl = resolvedUrl,
                                isViewOnce = item.isViewOnce,
                                safetyCaseId = null,
                                safetyBlurred = false,
                                replyTo = if (isFirstItem) replyTo else null
                            )
                        },
                        onFailure = { Result.failure(it) }
                    )
                }
            }

            sendStepResult.onSuccess {
                sentCount++
                sentIds.add(item.id)
            }.onFailure { err ->
                failedCount++
                if (firstError == null) {
                    firstError = err.message ?: "Failed to send media."
                }
            }

            coordinator.setSendingBatch(
                sending = true,
                progress = ((index + 1).toFloat() / readyItems.size.toFloat()).coerceIn(0.1f, 1f),
                error = firstError
            )
        }

        if (failedCount == 0 && sentCount > 0) {
            coordinator.clearAll()
        } else {
            sentIds.forEach { coordinator.removeItem(it) }
            coordinator.setSendingBatch(sending = false, progress = 0f, error = firstError)
        }

        return MediaBatchSendResult(
            sentCount = sentCount,
            failedCount = failedCount,
            firstError = firstError
        )
    }

    private fun persistLocalCopyIfNeeded(
        context: Context,
        returnedUrl: String?,
        preparedFile: File,
        prefix: String,
        ext: String
    ): String {
        if (!returnedUrl.isNullOrBlank() && returnedUrl.startsWith("http")) {
            return returnedUrl
        }
        val sentDir = File(context.filesDir, "sent_media").apply { mkdirs() }
        val persistent = File(sentDir, "${prefix}_${UUID.randomUUID().toString().take(8)}.$ext")
        return runCatching {
            preparedFile.copyTo(persistent, overwrite = true)
            persistent.absolutePath
        }.getOrElse {
            returnedUrl ?: preparedFile.absolutePath
        }
    }

    private fun dispatchMessage(
        repository: EchoTalkRepository,
        sourceKind: String,
        partnerId: String?,
        roomId: String?,
        text: String,
        mediaUrl: String,
        isViewOnce: Boolean,
        safetyCaseId: String?,
        safetyBlurred: Boolean,
        replyTo: ChatMessage?
    ): Result<Boolean> {
        return when (sourceKind) {
            "dm" -> {
                val targetId = partnerId ?: return Result.failure(IllegalArgumentException("Missing DM partner."))
                val (ok, err) = repository.sendDM(
                    recipientId = targetId,
                    text = text,
                    isViewOnce = isViewOnce,
                    mediaUrl = mediaUrl,
                    safetyCaseId = safetyCaseId,
                    safetyBlurred = safetyBlurred,
                    replyToId = replyTo?.id,
                    replyToSender = replyTo?.sender,
                    replyToText = replyTo?.text?.take(140)
                )
                if (ok) Result.success(true) else Result.failure(IllegalStateException(err ?: "Could not send message."))
            }

            "room" -> {
                val targetRoomId = roomId ?: return Result.failure(IllegalArgumentException("Missing room ID."))
                val ok = repository.sendRoomMessage(
                    roomId = targetRoomId,
                    text = text,
                    mediaUrl = mediaUrl,
                    isViewOnce = isViewOnce,
                    safetyCaseId = safetyCaseId,
                    safetyBlurred = safetyBlurred,
                    replyToId = replyTo?.id,
                    replyToSender = replyTo?.sender,
                    replyToText = replyTo?.text?.take(140)
                )
                if (ok) Result.success(true) else Result.failure(IllegalStateException("Could not send room message."))
            }

            else -> Result.failure(IllegalArgumentException("Unsupported sourceKind: $sourceKind"))
        }
    }
}
