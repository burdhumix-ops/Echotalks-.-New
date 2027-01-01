package co.znxdnd.echotalk

import android.app.Application
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.data.media.ReliableImageUploadEngine
import co.znxdnd.echotalk.data.media.ReliableImageUploadEngine.DetectedFormat
import co.znxdnd.echotalk.ui.components.AvatarIdentityGenerator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ImageUploadAndAvatarTest {

    @Test
    fun sniffFormat_detectsAllSupportedMagicBytes() {
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        val gif = "GIF89a......".toByteArray(Charsets.US_ASCII)
        val webp = "RIFF\u0000\u0000\u0000\u0000WEBP".toByteArray(Charsets.US_ASCII)
        val heic = byteArrayOf(0, 0, 0, 24) + "ftypheic".toByteArray(Charsets.US_ASCII)
        val mif1 = byteArrayOf(0, 0, 0, 24) + "ftypmif1".toByteArray(Charsets.US_ASCII)
        val unknown = "NOTANIMAGE123456".toByteArray(Charsets.US_ASCII)

        assertEquals(DetectedFormat.JPEG, ReliableImageUploadEngine.sniffFormat(null, jpeg))
        assertEquals(DetectedFormat.PNG, ReliableImageUploadEngine.sniffFormat("application/octet-stream", png))
        assertEquals(DetectedFormat.GIF, ReliableImageUploadEngine.sniffFormat(null, gif))
        assertEquals(DetectedFormat.WEBP, ReliableImageUploadEngine.sniffFormat(null, webp))
        assertEquals(DetectedFormat.HEIC, ReliableImageUploadEngine.sniffFormat(null, heic))
        assertEquals(DetectedFormat.HEIC, ReliableImageUploadEngine.sniffFormat("image/heif", mif1))
        assertNull(ReliableImageUploadEngine.sniffFormat("text/plain", unknown))
    }

    @Test
    fun readBytesCapped_rejectsEmptyAndOversizedFilesCleanly() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val emptyFile = File.createTempFile("empty_img_", ".jpg", app.cacheDir)
        val bigFile = File.createTempFile("big_img_", ".jpg", app.cacheDir)
        val okFile = File.createTempFile("ok_img_", ".jpg", app.cacheDir)
        try {
            emptyFile.writeBytes(ByteArray(0))
            bigFile.writeBytes(ByteArray(2048) { 0x42 })
            okFile.writeBytes(ByteArray(128) { 0x24 })

            val emptyResult = ReliableImageUploadEngine.readBytesCapped(
                app.contentResolver,
                Uri.fromFile(emptyFile),
                maxBytes = 1024
            )
            assertTrue(emptyResult.isFailure)
            assertTrue(emptyResult.exceptionOrNull()?.message.orEmpty().contains("empty", ignoreCase = true))

            val bigResult = ReliableImageUploadEngine.readBytesCapped(
                app.contentResolver,
                Uri.fromFile(bigFile),
                maxBytes = 1024
            )
            assertTrue(bigResult.isFailure)
            assertTrue(bigResult.exceptionOrNull()?.message.orEmpty().contains("too large", ignoreCase = true))

            val okResult = ReliableImageUploadEngine.readBytesCapped(
                app.contentResolver,
                Uri.fromFile(okFile),
                maxBytes = 1024
            )
            assertTrue(okResult.isSuccess)
            assertEquals(128, okResult.getOrThrow().size)
        } finally {
            emptyFile.delete()
            bigFile.delete()
            okFile.delete()
        }
    }

    @Test
    fun isTransientUploadError_distinguishesRetryableFromPermanent() {
        assertTrue(ReliableImageUploadEngine.isTransientUploadError(IOException("reset")))
        assertTrue(ReliableImageUploadEngine.isTransientUploadError(SocketTimeoutException("timed out")))
        assertTrue(ReliableImageUploadEngine.isTransientUploadError(RuntimeException("HTTP 503 Service Unavailable")))
        assertTrue(ReliableImageUploadEngine.isTransientUploadError(RuntimeException("429 rate limited")))

        assertFalse(ReliableImageUploadEngine.isTransientUploadError(CancellationException("cancelled")))
        assertFalse(ReliableImageUploadEngine.isTransientUploadError(RuntimeException("401 Unauthorized")))
        assertFalse(ReliableImageUploadEngine.isTransientUploadError(RuntimeException("403 Forbidden policy")))
        assertFalse(ReliableImageUploadEngine.isTransientUploadError(RuntimeException("413 Payload Too Large")))
        assertFalse(ReliableImageUploadEngine.isTransientUploadError(RuntimeException("Image blocked by safety check")))
    }

    @Test
    fun computeRetryDelayMs_isExponentialBoundedAndClampsNegatives() {
        val dNeg = ReliableImageUploadEngine.computeRetryDelayMs(-5, jitterRatio = 0.0)
        val d0 = ReliableImageUploadEngine.computeRetryDelayMs(0, jitterRatio = 0.0)
        val d1 = ReliableImageUploadEngine.computeRetryDelayMs(1, jitterRatio = 0.0)
        val d2 = ReliableImageUploadEngine.computeRetryDelayMs(2, jitterRatio = 0.0)
        val dHigh = ReliableImageUploadEngine.computeRetryDelayMs(99, jitterRatio = 0.35)

        assertEquals(d0, dNeg)
        assertTrue(d1 > d0)
        assertTrue(d2 > d1)
        assertTrue(dHigh <= 5_000L)
    }

    @Test
    fun executeWithRetry_retriesTransientAndStopsOnPermanent() = runTest {
        var transientAttempts = 0
        val ok = ReliableImageUploadEngine.executeWithRetry("upload_test", maxRetries = 2) {
            transientAttempts++
            if (transientAttempts < 2) throw SocketTimeoutException("temporary glitch")
            "https://example.test/ok.jpg"
        }
        assertTrue(ok.isSuccess)
        assertEquals(2, transientAttempts)

        var permanentAttempts = 0
        val fail = ReliableImageUploadEngine.executeWithRetry("upload_perm", maxRetries = 2) {
            permanentAttempts++
            throw IllegalStateException("403 policy violation")
        }
        assertTrue(fail.isFailure)
        assertEquals(1, permanentAttempts)
    }

    @Test
    fun mapFriendlyError_hidesRawJsonAndExceptions() {
        val jsonErr = RuntimeException("{\"error\":\"InternalException\",\"status\":500}")
        val mapped = ReliableImageUploadEngine.mapFriendlyError(jsonErr, "Fallback message")
        assertEquals("Fallback message", mapped)

        val sizeErr = RuntimeException("413 payload too large")
        assertTrue(ReliableImageUploadEngine.mapFriendlyError(sizeErr).contains("too large", ignoreCase = true))

        val authErr = RuntimeException("401 unauthorized jwt expired")
        assertTrue(ReliableImageUploadEngine.mapFriendlyError(authErr).contains("session expired", ignoreCase = true))
    }

    @Test
    fun avatarInitials_extractsGraphemeSafeInitials() {
        assertEquals("ML", AvatarIdentityGenerator.extractInitials("Maya Lin"))
        assertEquals("Z", AvatarIdentityGenerator.extractInitials("Zavier"))
        assertEquals("AR", AvatarIdentityGenerator.extractInitials("@alex_rivera"))
        assertEquals("JS", AvatarIdentityGenerator.extractInitials("  john  doe smith "))
        assertEquals("", AvatarIdentityGenerator.extractInitials(""))
        assertEquals("", AvatarIdentityGenerator.extractInitials("!!!"))
    }

    @Test
    fun avatarStyle_isDeterministicAndVariedAcrossUsers() {
        val s1 = AvatarIdentityGenerator.styleFor(userId = "usr_1001", displayName = "Maya Lin")
        val s2 = AvatarIdentityGenerator.styleFor(userId = "usr_1001", displayName = "Maya Lin")
        assertEquals(s1.id, s2.id)
        assertEquals(s1.highlightOffsetX, s2.highlightOffsetX, 0f)
        assertEquals(s1.highlightOffsetY, s2.highlightOffsetY, 0f)

        val distinctPaletteIds = mutableSetOf<String>()
        val distinctOrbCoords = mutableSetOf<Pair<Float, Float>>()
        for (i in 1..20) {
            val style = AvatarIdentityGenerator.styleFor(
                userId = "user_alpha_$i",
                displayName = "Member $i"
            )
            distinctPaletteIds.add(style.id)
            distinctOrbCoords.add(style.highlightOffsetX to style.highlightOffsetY)
        }
        assertTrue("Expected varied palettes across 20 users, got $distinctPaletteIds", distinctPaletteIds.size >= 6)
        assertTrue("Expected varied highlight orb positions", distinctOrbCoords.size >= 10)

        val blankStyle = AvatarIdentityGenerator.styleFor(userId = "", displayName = "")
        assertNotEquals("", blankStyle.id)
    }

    @Test
    fun readFileBytesCapped_andSafeMoveFile_behaveReliably() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val src = File.createTempFile("move_src_", ".tmp", app.cacheDir)
        val dst = File(app.cacheDir, "move_dst_${System.nanoTime()}.bin")
        val missing = File(app.cacheDir, "definitely_missing_${System.nanoTime()}.bin")
        try {
            src.writeBytes(ByteArray(512) { 0x5A })

            val missingRes = ReliableImageUploadEngine.readFileBytesCapped(missing, maxBytes = 1024)
            assertTrue(missingRes.isFailure)

            val overRes = ReliableImageUploadEngine.readFileBytesCapped(src, maxBytes = 256)
            assertTrue(overRes.isFailure)
            assertTrue(overRes.exceptionOrNull()?.message.orEmpty().contains("large", ignoreCase = true))

            val okRes = ReliableImageUploadEngine.readFileBytesCapped(src, maxBytes = 1024)
            assertTrue(okRes.isSuccess)
            assertEquals(512, okRes.getOrThrow().size)

            assertTrue(ReliableImageUploadEngine.safeMoveFile(src, dst))
            assertTrue(dst.exists())
            assertEquals(512L, dst.length())
            assertFalse(src.exists())
        } finally {
            src.delete()
            dst.delete()
        }
    }
}
