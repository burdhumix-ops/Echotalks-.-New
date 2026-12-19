package co.znxdnd.echotalk

import android.net.Uri
import co.znxdnd.echotalk.data.media.MediaImportConfig
import co.znxdnd.echotalk.data.media.MediaImportFormatting
import co.znxdnd.echotalk.data.media.MediaKind
import co.znxdnd.echotalk.data.media.MediaPrepStatus
import co.znxdnd.echotalk.data.media.MediaStagingUiState
import co.znxdnd.echotalk.data.media.StagedMediaItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = EchoTalkApplication::class)
class MediaImportFormattingTest {

    @Test
    fun `formatBytes handles zero kilobytes and megabytes`() {
        assertEquals("0 KB", MediaImportFormatting.formatBytes(0L))
        assertEquals("0 KB", MediaImportFormatting.formatBytes(-10L))
        assertEquals("1 KB", MediaImportFormatting.formatBytes(120L))
        assertEquals("512 KB", MediaImportFormatting.formatBytes(512L * 1024L))
        assertEquals("1.5 MB", MediaImportFormatting.formatBytes((1.5 * 1024.0 * 1024.0).toLong()))
    }

    @Test
    fun `formatDuration formats zero subsecond and multi-minute durations`() {
        assertEquals("0:00", MediaImportFormatting.formatDuration(0L))
        assertEquals("0:00", MediaImportFormatting.formatDuration(-500L))
        assertEquals("0:01", MediaImportFormatting.formatDuration(200L))
        assertEquals("0:07", MediaImportFormatting.formatDuration(7_000L))
        assertEquals("1:30", MediaImportFormatting.formatDuration(90_000L))
    }

    @Test
    fun `isVideoReference detects video extensions markers and ignores images`() {
        assertTrue(MediaImportFormatting.isVideoReference("https://cdn.example.com/clip.mp4"))
        assertTrue(MediaImportFormatting.isVideoReference("https://cdn.example.com/clip.MOV?token=abc"))
        assertTrue(MediaImportFormatting.isVideoReference("https://cdn.example.com/clip.webm#fragment"))
        assertTrue(MediaImportFormatting.isVideoReference("https://cdn.example.com/clip.m4v"))
        assertTrue(MediaImportFormatting.isVideoReference("https://cdn.example.com/clip.3gp"))
        assertTrue(MediaImportFormatting.isVideoReference("/data/user/0/app/files/sent_media/chat_video_12345.mp4"))
        assertTrue(MediaImportFormatting.isVideoReference("https://cdn.example.com/media/view?id=123#echovid"))

        assertFalse(MediaImportFormatting.isVideoReference(null))
        assertFalse(MediaImportFormatting.isVideoReference(""))
        assertFalse(MediaImportFormatting.isVideoReference("https://cdn.example.com/photo.jpg"))
        assertFalse(MediaImportFormatting.isVideoReference("https://cdn.example.com/photo.png?w=240"))
    }

    @Test
    fun `computeRemainingPickerLimit respects remaining capacity and minimum one`() {
        assertEquals(10, MediaImportFormatting.computeRemainingPickerLimit(0, 10))
        assertEquals(3, MediaImportFormatting.computeRemainingPickerLimit(7, 10))
        assertEquals(1, MediaImportFormatting.computeRemainingPickerLimit(6, 6))
        assertEquals(1, MediaImportFormatting.computeRemainingPickerLimit(12, 10))
    }

    @Test
    fun `MediaStagingUiState computes counts totals and active item accurately`() {
        val emptyState = MediaStagingUiState()
        assertFalse(emptyState.hasAnyItems)
        assertFalse(emptyState.allReady)
        assertNull(emptyState.activeItem)
        assertEquals(0, emptyState.readyCount)
        assertEquals(0, emptyState.preparingCount)

        val item1 = StagedMediaItem(
            id = "1",
            sourceUri = Uri.parse("content://media/1"),
            kind = MediaKind.IMAGE,
            isViewOnce = false,
            status = MediaPrepStatus.Ready(
                preparedFile = File("/tmp/p1.jpg"),
                mimeType = "image/jpeg",
                width = 1080,
                height = 1080,
                sizeBytes = 250_000L,
                originalSizeBytes = 1_200_000L
            )
        )
        val item2 = StagedMediaItem(
            id = "2",
            sourceUri = Uri.parse("content://media/2"),
            kind = MediaKind.VIDEO,
            isViewOnce = true,
            status = MediaPrepStatus.Preparing(progress = 0.5f, stageLabel = "Optimizing...")
        )

        val mixedState = MediaStagingUiState(
            items = listOf(item1, item2),
            activeIndex = 5
        )
        assertTrue(mixedState.hasAnyItems)
        assertEquals(1, mixedState.readyCount)
        assertEquals(1, mixedState.preparingCount)
        assertFalse(mixedState.allReady)
        assertTrue(mixedState.anyViewOnce)
        assertEquals("2", mixedState.activeItem?.id)
        assertEquals(1_200_000L, mixedState.totalOriginalBytes)
        assertEquals(250_000L, mixedState.totalPreparedBytes)

        val allReadyState = mixedState.copy(
            items = listOf(
                item1,
                item2.copy(
                    status = MediaPrepStatus.Ready(
                        preparedFile = File("/tmp/p2.mp4"),
                        mimeType = "video/mp4",
                        width = 1280,
                        height = 720,
                        durationMs = 8_000L,
                        sizeBytes = 900_000L,
                        originalSizeBytes = 3_000_000L
                    )
                )
            )
        )
        assertTrue(allReadyState.allReady)
        assertEquals(2, allReadyState.readyCount)
        assertEquals(0, allReadyState.preparingCount)
        assertEquals(4_200_000L, allReadyState.totalOriginalBytes)
        assertEquals(1_150_000L, allReadyState.totalPreparedBytes)

        val config = MediaImportConfig()
        assertEquals(10, config.maxItems)
        assertTrue(config.allowVideo)
        assertTrue(config.allowViewOnce)
    }
}
