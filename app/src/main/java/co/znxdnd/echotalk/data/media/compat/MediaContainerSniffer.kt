package co.znxdnd.echotalk.data.media.compat

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.FileInputStream

/**
 * Inspects container magic bytes and stream sizes without trusting filename extensions.
 */
internal object MediaContainerSniffer {

    fun isImageHeader(mime: String?): Boolean = mime?.startsWith("image/") == true

    fun resolveSizeBytes(context: Context, uri: Uri): Long {
        if (uri.scheme == "file") {
            return uri.path?.let { File(it).length() } ?: 0L
        }
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getLong(0) else 0L
            } ?: 0L
        }.getOrDefault(0L)
    }

    fun readMagicHeader(context: Context, uri: Uri): ByteArray = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val buf = ByteArray(32)
            val n = input.read(buf)
            if (n > 0) buf.copyOf(n) else ByteArray(0)
        } ?: ByteArray(0)
    }.getOrDefault(ByteArray(0))

    fun readMagicHeader(file: File): ByteArray = runCatching {
        FileInputStream(file).use { input ->
            val buf = ByteArray(32)
            val n = input.read(buf)
            if (n > 0) buf.copyOf(n) else ByteArray(0)
        }
    }.getOrDefault(ByteArray(0))

    fun sniffContainerMime(header: ByteArray): String? {
        if (header.size < 4) return null
        if (header[0] == 0xFF.toByte() && header[1] == 0xD8.toByte() && header[2] == 0xFF.toByte()) return "image/jpeg"
        if (header.size >= 8 && header[0] == 0x89.toByte() && header[1] == 0x50.toByte() &&
            header[2] == 0x4E.toByte() && header[3] == 0x47.toByte()
        ) return "image/png"
        if (header.size >= 6 && String(header, 0, 4, Charsets.US_ASCII) == "GIF8") return "image/gif"
        if (header[0] == 0x42.toByte() && header[1] == 0x4D.toByte()) return "image/bmp"
        if (header.size >= 12 && String(header, 0, 4, Charsets.US_ASCII) == "RIFF") {
            val tag = String(header, 8, 4, Charsets.US_ASCII)
            if (tag == "WEBP") return "image/webp"
            if (tag == "WAVE") return "audio/wav"
        }
        if (header[0] == 0x1A.toByte() && header[1] == 0x45.toByte() &&
            header[2] == 0xDF.toByte() && header[3] == 0xA3.toByte()
        ) return "video/webm"
        if (header.size >= 12 && String(header, 4, 4, Charsets.US_ASCII) == "ftyp") {
            return when (String(header, 8, 4, Charsets.US_ASCII).lowercase()) {
                "heic", "heix", "hevc", "hevx" -> "image/heic"
                "mif1", "msf1" -> "image/heif"
                "avif", "avis" -> "image/avif"
                "m4a ", "m4b " -> "audio/mp4"
                "3gp4", "3gp5", "3gp6", "3g2a" -> "video/3gpp"
                else -> "video/mp4"
            }
        }
        if (String(header, 0, 4, Charsets.US_ASCII) == "OggS") return "audio/ogg"
        if (String(header, 0, 4, Charsets.US_ASCII) == "fLaC") return "audio/flac"
        if (String(header, 0, 3, Charsets.US_ASCII) == "ID3") return "audio/mpeg"
        return null
    }
}
