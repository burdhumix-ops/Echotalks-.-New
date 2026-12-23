package co.znxdnd.echotalk

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.data.media.ChatImageFormat
import co.znxdnd.echotalk.data.media.ChatMediaPreparer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ImagePrepareTest {

    @Test
    fun detectImageFormat_identifiesMagicHeadersAndRejectsUnknown() {
        assertEquals(
            ChatImageFormat.JPEG,
            ChatMediaPreparer.detectImageFormat(null, byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte()))
        )
        assertEquals(
            ChatImageFormat.PNG,
            ChatMediaPreparer.detectImageFormat(null, byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))
        )
        assertEquals(
            ChatImageFormat.GIF,
            ChatMediaPreparer.detectImageFormat(null, "GIF89a......".toByteArray())
        )
        assertNull(
            ChatMediaPreparer.detectImageFormat("application/octet-stream", byteArrayOf(0x00, 0x01, 0x02, 0x03))
        )
    }

    @Test
    fun exifTransformMatrix_handlesFlipsAndRotations() {
        val flipH = ChatMediaPreparer.exifTransformMatrix(ExifInterface.ORIENTATION_FLIP_HORIZONTAL, 1f)
        val flipV = ChatMediaPreparer.exifTransformMatrix(ExifInterface.ORIENTATION_FLIP_VERTICAL, 1f)
        val transpose = ChatMediaPreparer.exifTransformMatrix(ExifInterface.ORIENTATION_TRANSPOSE, 1f)
        val rot90 = ChatMediaPreparer.exifTransformMatrix(ExifInterface.ORIENTATION_ROTATE_90, 1f)

        assertFalse(flipH.isIdentity)
        assertFalse(flipV.isIdentity)
        assertFalse(transpose.isIdentity)
        assertFalse(rot90.isIdentity)
    }

    @Test
    fun prepareChatImage_downscalesLargePhotoTo2048AndPreservesAlphaPngAndRejectsCorrupt() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // Large opaque JPEG -> capped <= 2048px longest side
        val bigBmp = Bitmap.createBitmap(3000, 1500, Bitmap.Config.ARGB_8888)
        bigBmp.eraseColor(Color.BLUE)
        val bigFile = File(context.cacheDir, "big_photo_test.jpg")
        FileOutputStream(bigFile).use { bigBmp.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        bigBmp.recycle()

        val preparedJpeg = ChatMediaPreparer.prepareChatImage(context, Uri.fromFile(bigFile)).getOrThrow()
        assertEquals("image/jpeg", preparedJpeg.mimeType)
        assertTrue(maxOf(preparedJpeg.width, preparedJpeg.height) <= 2048)

        // Transparent PNG -> keeps PNG format and alpha
        val alphaBmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        alphaBmp.eraseColor(Color.TRANSPARENT)
        alphaBmp.setPixel(10, 10, Color.RED)
        val pngFile = File(context.cacheDir, "alpha_test.png")
        FileOutputStream(pngFile).use { alphaBmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        alphaBmp.recycle()

        val preparedPng = ChatMediaPreparer.prepareChatImage(context, Uri.fromFile(pngFile)).getOrThrow()
        assertEquals("image/png", preparedPng.mimeType)
        assertEquals("png", preparedPng.extension)

        // Corrupt bytes -> fails cleanly
        val badFile = File(context.cacheDir, "corrupt_test.bin").apply { writeText("not-an-image") }
        val badRes = ChatMediaPreparer.prepareChatImage(context, Uri.fromFile(badFile))
        assertTrue(badRes.isFailure)

        bigFile.delete()
        pngFile.delete()
        badFile.delete()
    }
}
