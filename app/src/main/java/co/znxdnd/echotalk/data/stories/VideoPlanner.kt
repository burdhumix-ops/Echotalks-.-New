package co.znxdnd.echotalk.data.stories

/** Facts about a video read from the file before anything is changed. */
data class VideoInfo(
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val rotationDegrees: Int,
    val bitrate: Int,
    val frameRate: Float?,
    val isHdr: Boolean,
    val hasLocation: Boolean,
    val sizeBytes: Long
) {
    /** The shorter side of the picture as the viewer sees it. */
    val shortSide: Int get() = minOf(width, height)
}

sealed interface VideoPlan {
    data class KeepOriginal(val note: String = "") : VideoPlan
    data class Transcode(val targetShortSide: Int?, val bitrate: Int) : VideoPlan
    data class Reject(val message: String) : VideoPlan
}

object VideoPlanner {
    private const val UNKNOWN_BITRATE_FALLBACK = 12_000_000

    fun plan(info: VideoInfo, quality: StoryQuality, removeLocation: Boolean): VideoPlan {
        if (!StoryRules.isVideoLengthOk(info.durationMs)) {
            return VideoPlan.Reject("Videos can be up to 90 seconds.")
        }
        val locationToRemove = removeLocation && info.hasLocation
        val sourceBitrate = if (info.bitrate > 0) info.bitrate else UNKNOWN_BITRATE_FALLBACK
        val maxShort = StoryRules.videoMaxShortSide(quality)
        val maxBitrate = StoryRules.videoMaxBitrate(quality)

        if (maxShort == null || maxBitrate == null) {
            if (info.sizeBytes > StoryRules.MAX_ORIGINAL_VIDEO_BYTES) {
                return VideoPlan.Reject("This video is too large to keep as original. Choose HD or SD.")
            }
            if (!locationToRemove) return VideoPlan.KeepOriginal()
            if (info.isHdr) {
                return VideoPlan.Reject("HDR videos can't have their location removed yet. Choose another video.")
            }
            return VideoPlan.Transcode(targetShortSide = null, bitrate = sourceBitrate)
        }

        if (info.isHdr && locationToRemove) {
            return VideoPlan.Reject("HDR videos can't have their location removed yet. Choose another video.")
        }
        if (info.isHdr) {
            return VideoPlan.KeepOriginal("HDR videos stay at original quality.")
        }
        val needsScale = info.shortSide > maxShort
        val needsBitrateCut = sourceBitrate > maxBitrate
        if (!needsScale && !needsBitrateCut && !locationToRemove) {
            return VideoPlan.KeepOriginal("This video is already within the ${quality.label} limits, so it was not re-encoded.")
        }
        return VideoPlan.Transcode(
            targetShortSide = if (needsScale) maxShort else null,
            bitrate = minOf(sourceBitrate, maxBitrate)
        )
    }
}
