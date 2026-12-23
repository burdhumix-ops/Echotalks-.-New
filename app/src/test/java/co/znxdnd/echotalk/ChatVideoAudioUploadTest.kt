package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.media.ChatMediaPreparer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile

class ChatVideoAudioUploadTest {

    @Test
    fun prepareVideoUpload_acceptsValidMp4Within20Mb() {
        val tmp = File.createTempFile("chat_vid_ok_", ".mp4")
        tmp.writeBytes(byteArrayOf(0x00, 0x00, 0x00, 0x18, 0x66, 0x74, 0x79, 0x70))

        val res = ChatMediaPreparer.prepareVideoUpload(tmp).getOrThrow()
        assertEquals("video/mp4", res.mimeType)
        assertEquals("mp4", res.extension)
        assertEquals(8, res.bytes.size)

        tmp.delete()
    }

    @Test
    fun prepareAudioUpload_mapsWavAndM4aAndRejectsOver20Mb() {
        val wav = File.createTempFile("voice_ok_", ".wav")
        wav.writeBytes("RIFF1234WAVE".toByteArray())
        val wavRes = ChatMediaPreparer.prepareAudioUpload(wav).getOrThrow()
        assertEquals("audio/wav", wavRes.mimeType)
        assertEquals("wav", wavRes.extension)

        val m4a = File.createTempFile("voice_m4a_", ".m4a")
        m4a.writeBytes(byteArrayOf(1, 2, 3, 4))
        val m4aRes = ChatMediaPreparer.prepareAudioUpload(m4a).getOrThrow()
        assertEquals("audio/mp4", m4aRes.mimeType)
        assertEquals("m4a", m4aRes.extension)

        val huge = File.createTempFile("voice_huge_", ".wav")
        RandomAccessFile(huge, "rw").use { raf ->
            raf.setLength(ChatMediaPreparer.CHAT_MEDIA_MAX_BYTES + 1024L)
        }
        val err = ChatMediaPreparer.prepareAudioUpload(huge)
        assertTrue(err.isFailure)
        assertTrue(err.exceptionOrNull()?.message?.contains("20 MB") == true)

        wav.delete()
        m4a.delete()
        huge.delete()
    }
}
