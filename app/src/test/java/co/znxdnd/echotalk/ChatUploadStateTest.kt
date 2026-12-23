package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.media.ChatMediaPreparer
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChatUploadStateTest {

    @Test
    fun friendlyUploadErrors_surfaceActionableTextWithoutLeakingInternals() {
        val bucketMsg = ChatMediaPreparer.mapFriendlyUploadError(IllegalStateException("Bucket chat-media not found"))
        val sizeMsg = ChatMediaPreparer.mapFriendlyUploadError(IllegalStateException("HTTP 413 Payload Too Large"))
        val netMsg = ChatMediaPreparer.mapFriendlyUploadError(IllegalStateException("Unable to resolve host supabase.co"))

        assertTrue(bucketMsg.contains("storage", ignoreCase = true))
        assertTrue(sizeMsg.contains("20 MB"))
        assertTrue(netMsg.contains("Retry", ignoreCase = true))
    }

    @Test
    fun failedDmRecord_keepsAttachmentAndRetriesCleanly() {
        val repo = EchoTalkRepository.getInstance()
        repo.resetForTesting()
        repo.loadDemoFixturesForTesting("owner-upload-retry")
        val partnerId = repo.users.value.first { it.id != repo.currentUser.value.id }.id

        val failed = repo.recordFailedDM(
            recipientId = partnerId,
            text = "Voice message (0:06)",
            mediaUrl = "/tmp/voice_retry.wav",
            isAudio = true,
            audioDuration = "0:06"
        )
        assertEquals("failed", failed.status)
        assertTrue(failed.isAudio)

        val (ok, err) = repo.retryFailedDM(partnerId, failed.id)
        assertTrue("Expected retry to succeed, err=$err", ok)
        val latest = repo.dms.value[partnerId].orEmpty().last()
        assertEquals("sent", latest.status)
    }
}
