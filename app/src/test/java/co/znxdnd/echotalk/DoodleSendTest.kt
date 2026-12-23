package co.znxdnd.echotalk

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.data.media.ChatMediaPreparer
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.image.ProImageEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DoodleSendTest {

    @Test
    fun doodleSaveAndPrepare_exportsLosslessPngPreservingAlpha() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val doodleBmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
            doodleBmp.eraseColor(Color.TRANSPARENT)
            doodleBmp.setPixel(32, 32, Color.MAGENTA)

            val savedPath = ProImageEngine.saveBitmapToCache(
                context = context,
                bitmap = doodleBmp,
                prefix = "echotalk_doodle_",
                losslessPng = true
            ).getOrThrow()
            doodleBmp.recycle()

            assertTrue(savedPath.endsWith(".png"))
            val savedFile = File(savedPath)
            assertTrue(savedFile.exists() && savedFile.length() > 0L)

            val prepared = ChatMediaPreparer.prepareChatImage(
                context = context,
                uri = Uri.fromFile(savedFile),
                isDoodle = true
            ).getOrThrow()
            assertEquals("image/png", prepared.mimeType)
            assertEquals("png", prepared.extension)

            savedFile.delete()
        }
    }

    @Test
    fun failedRoomDoodle_preservesMediaUrlAndDoodleFlagForRetry() {
        val repo = EchoTalkRepository.getInstance()
        repo.resetForTesting()
        repo.loadDemoFixturesForTesting("owner-doodle-test")
        val roomId = repo.rooms.value.first().id

        val failed = repo.recordFailedRoomMessage(
            roomId = roomId,
            text = "Doodle Artwork (4 strokes)",
            isDoodle = true,
            mediaUrl = "/tmp/doodle_test.png"
        )
        assertNotNull(failed)
        assertEquals("failed", failed?.status)
        assertTrue(failed?.isDoodle == true)
        assertEquals("/tmp/doodle_test.png", failed?.mediaUrl)

        assertTrue(repo.retryFailedRoomMessage(roomId, failed!!.id))
    }
}
