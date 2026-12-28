package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.model.MUSIC_MESSAGE_TYPE
import co.znxdnd.echotalk.data.model.MUSIC_SHARE_NOTIFICATION_TEXT
import co.znxdnd.echotalk.data.model.MusicDataDto
import co.znxdnd.echotalk.data.model.MusicSourceType
import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.data.model.MusicTrackCodec
import co.znxdnd.echotalk.data.model.detectLegacyMusicTrack
import co.znxdnd.echotalk.data.model.resolveMusicTrack
import co.znxdnd.echotalk.data.model.sourcePillLabel
import co.znxdnd.echotalk.data.model.toMusicDataDto
import co.znxdnd.echotalk.data.remote.DirectMessageDto
import co.znxdnd.echotalk.data.remote.SupabaseMappers.toDomain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LegacyMusicMessageTest {

    @Test
    fun structuredMusicDataRoundTripsWithoutStreamUrlsOrFilePaths() {
        val track = MusicTrack(
            videoId = "ref-001",
            title = "Midnight Harbor",
            artist = "Echo Ensemble",
            thumbnailUrl = "https://cdn.example.invalid/art.png",
            durationSeconds = 215,
            previewAudioUrl = "https://stream.example.invalid/audio.mp3",
            sourcePlatform = "EchoTalk Licensed"
        )
        val dto = track.toMusicDataDto()
        assertEquals("Midnight Harbor", dto.title)
        assertEquals("Echo Ensemble", dto.artist)
        assertEquals("licensed", dto.source)
        assertEquals("ref-001", dto.trackRef)
        assertEquals(215_000L, dto.durationMs)
        assertTrue(dto.offlineAllowed)

        val restored = dto.toMusicTrack()
        assertNotNull(restored)
        assertEquals(MusicSourceType.LICENSED, restored!!.sourceType)
        assertEquals("Licensed", restored.sourcePillLabel())
        assertNull(restored.previewAudioUrl)
    }

    @Test
    fun localFilePathArtworkIsStrippedFromMusicData() {
        val track = MusicTrack(
            videoId = "ref-upload",
            title = "Voice Demo",
            artist = "Member",
            thumbnailUrl = "file:///data/user/0/cache/cover.png",
            durationSeconds = 90,
            sourcePlatform = "Shared Upload"
        )
        val dto = track.toMusicDataDto()
        assertEquals("", dto.artwork)
        assertEquals("upload", dto.source)
        assertEquals("Shared file", track.sourcePillLabel())
    }

    @Test
    fun legacyCodecMessageStillDecodesWithoutMutatingSource() {
        val original = MusicTrack(
            videoId = "legacy-id",
            title = "Harbor Lights",
            artist = "Old Band",
            thumbnailUrl = "",
            durationSeconds = 180,
            sourcePlatform = "Online Stream"
        )
        val encoded = MusicTrackCodec.encode(original)
        val dm = DirectMessageDto(
            id = "dm-1",
            conversationId = "c-1",
            senderId = "u-1",
            senderName = "Alex",
            content = "Harbor Lights — Old Band",
            messageType = "audio",
            stickerPackId = encoded
        )
        val domain = dm.toDomain()
        assertTrue(domain.isMusic)
        assertFalse(domain.isAudio)
        assertEquals("Harbor Lights", domain.musicTrack?.title)
        // Stored DTO fields remain untouched
        assertEquals("audio", dm.messageType)
        assertEquals(encoded, dm.stickerPackId)
    }

    @Test
    fun legacyPrefixedTextIsDetectedReadOnly() {
        val detected = detectLegacyMusicTrack(
            text = "Shared a song: Lanterns — North Coast",
            stickerPackId = null,
            audioDuration = "3:05"
        )
        assertNotNull(detected)
        assertEquals("Lanterns", detected!!.title)
        assertEquals("North Coast", detected.artist)
        assertEquals(185, detected.durationSeconds)
    }

    @Test
    fun newMusicTypePrefersStructuredMusicData() {
        val musicData = MusicDataDto(
            title = "Quiet Tide",
            artist = "Harbor Trio",
            artwork = "https://cdn.example.invalid/quiet.png",
            source = "online",
            trackRef = "trk-77",
            durationMs = 150_000L,
            offlineAllowed = false
        )
        val resolved = resolveMusicTrack(
            messageType = MUSIC_MESSAGE_TYPE,
            musicData = musicData,
            stickerPackId = null,
            content = MUSIC_SHARE_NOTIFICATION_TEXT
        )
        assertNotNull(resolved)
        assertEquals("Quiet Tide", resolved!!.title)
        assertEquals("trk-77", resolved.videoId)
        assertEquals("Online only", resolved.sourcePillLabel())
    }
}
