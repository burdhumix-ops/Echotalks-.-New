package co.znxdnd.echotalk

import co.znxdnd.echotalk.chatmedia.ChatMediaKind
import co.znxdnd.echotalk.chatmedia.ChatMediaPipeline
import co.znxdnd.echotalk.chatmedia.IntakeResult
import co.znxdnd.echotalk.chatmedia.PreparedFile
import co.znxdnd.echotalk.chatmedia.SafetyIntake
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SendWithMediaTest {

    @Test
    fun intakeRequestBody_omitsItemRefAndIncludesRequiredFields() {
        val prepared = PreparedFile(byteArrayOf(1, 2, 3), "image/jpeg", "jpg")
        val body = SafetyIntake.buildRequestBody(
            prepared = prepared,
            sourceKind = "dm",
            conversationId = "conv-123",
            roomId = null
        )
        assertTrue(body.containsKey("bytes_base64"))
        assertTrue(body.containsKey("mime_type"))
        assertTrue(body.containsKey("source_kind"))
        assertTrue(body.containsKey("conversation_id"))
        assertFalse("Must never send item_ref", body.containsKey("item_ref"))
        assertFalse(body.containsKey("room_id"))
    }

    @Test
    fun interpretIntake_handlesUnconfiguredBlurredUnblurredAndBlocked() {
        assertNull(ChatMediaPipeline.interpretIntake(IntakeResult(decision = "unconfigured")))

        val blurred = ChatMediaPipeline.interpretIntake(
            IntakeResult(decision = "deliver_blurred", blurred = true, mediaUrl = "https://cdn.example/a.jpg")
        )
        assertNotNull(blurred)
        assertTrue(blurred!!.blurred)
        assertFalse(blurred.blocked)

        val unblurred = ChatMediaPipeline.interpretIntake(
            IntakeResult(decision = "deliver_unblurred", mediaUrl = "https://cdn.example/b.jpg")
        )
        assertNotNull(unblurred)
        assertFalse(unblurred!!.blurred)
        assertEquals("https://cdn.example/b.jpg", unblurred.url)

        val blocked = ChatMediaPipeline.interpretIntake(
            IntakeResult(decision = "block_csam", blocked = true)
        )
        assertNotNull(blocked)
        assertTrue(blocked!!.blocked)
        assertEquals("This file can't be sent.", blocked.userMessage)
    }

    @Test
    fun pipeline_rejectsImagesOver900Kb() = runBlocking {
        val oversized = PreparedFile(ByteArray(900 * 1024 + 1), "image/jpeg", "jpg")
        val res = ChatMediaPipeline.send(
            prepared = oversized,
            kind = ChatMediaKind.IMAGE,
            sourceKind = "dm",
            conversationId = "conv-1",
            roomId = null
        )
        assertTrue(res.isFailure)
        assertTrue(res.exceptionOrNull()?.message?.contains("too large", ignoreCase = true) == true)
    }

    @Test
    fun uploadPath_usesChatMediaUidUuidExtensionFormat() {
        val path = ChatMediaPipeline.buildUploadPath("user-abc", ".PNG")
        assertTrue(path.startsWith("user-abc/"))
        assertTrue(path.endsWith(".png"))
        assertEquals("chat-media", ChatMediaPipeline.BUCKET_CHAT_MEDIA)
    }

    @Test
    fun sendDmAndRoomWithMediaUrl_preserveUrl() {
        val repo = EchoTalkRepository.getInstance()
        repo.resetForTesting()
        repo.loadDemoFixturesForTesting("owner-media-test")
        val partnerId = repo.users.value.first { it.id != repo.currentUser.value.id }.id
        val roomId = repo.rooms.value.first().id

        val (dmOk, _) = repo.sendDM(
            recipientId = partnerId,
            text = "Photo",
            mediaUrl = "https://cdn.example/dm.jpg"
        )
        assertTrue(dmOk)
        assertEquals("https://cdn.example/dm.jpg", repo.dms.value[partnerId].orEmpty().last().mediaUrl)

        val roomOk = repo.sendRoomMessage(
            roomId = roomId,
            text = "Room photo",
            mediaUrl = "https://cdn.example/room.jpg"
        )
        assertTrue(roomOk)
        assertEquals("https://cdn.example/room.jpg", repo.rooms.value.first { it.id == roomId }.messages.last().mediaUrl)
    }
}
