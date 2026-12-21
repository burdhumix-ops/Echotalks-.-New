package co.znxdnd.echotalk.ui.screens.editor

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.MediaStore
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream

internal fun editorToolIcon(tool: EditorTool): ImageVector = when (tool) {
    EditorTool.TRIM -> Icons.Default.ContentCut
    EditorTool.SPEED -> Icons.Default.Speed
    EditorTool.FILTERS -> Icons.Default.FilterVintage
    EditorTool.ADJUST -> Icons.Default.Tune
    EditorTool.CROP -> Icons.Default.Crop
    EditorTool.TEXT -> Icons.Default.TextFields
    EditorTool.STICKERS -> Icons.Default.EmojiEmotions
    EditorTool.DRAW -> Icons.Default.Brush
    EditorTool.MUSIC -> Icons.Default.MusicNote
    EditorTool.VOICE -> Icons.Default.Mic
    EditorTool.CAPTIONS -> Icons.Default.ClosedCaption
    EditorTool.COVER -> Icons.Default.Image
    EditorTool.VOLUME -> Icons.AutoMirrored.Filled.VolumeUp
    EditorTool.AI_SUGGEST -> Icons.Default.AutoAwesome
}

internal suspend fun saveEditorFileToGallery(
    context: Context,
    file: File,
    mimeType: String
): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val collection = when {
            mimeType.startsWith("video/") -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            mimeType.startsWith("audio/") -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            else -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }
        val uri = context.contentResolver.insert(collection, values) ?: return@runCatching false
        context.contentResolver.openOutputStream(uri)?.use { out ->
            FileInputStream(file).use { input -> input.copyTo(out) }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            context.contentResolver.update(uri, values, null, null)
        }
        true
    }.getOrDefault(false)
}

internal fun shareEditorFile(context: Context, file: File, mimeType: String) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share"))
    }
}
