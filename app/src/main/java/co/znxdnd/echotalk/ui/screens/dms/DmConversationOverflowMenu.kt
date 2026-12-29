package co.znxdnd.echotalk.ui.screens.dms

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import co.znxdnd.echotalk.ui.components.media.GalleryTab

@Composable
internal fun DmConversationOverflowMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    isPageTranslationOn: Boolean,
    chatRewindAvailable: Boolean,
    isPartnerBlocked: Boolean,
    isPinned: Boolean = false,
    isArchived: Boolean = false,
    hasPartnerBio: Boolean = false,
    onToggleChatSearch: () -> Unit,
    onOpenSharedMedia: (GalleryTab) -> Unit,
    onToggleTranslation: (Boolean) -> Unit,
    onOpenTranslateBio: () -> Unit = {},
    onTogglePinChat: () -> Unit = {},
    onToggleArchiveChat: () -> Unit = {},
    onOpenChatTheme: () -> Unit = {},
    onOpenWallpaper: () -> Unit,
    onOpenAccentPicker: () -> Unit,
    onOpenRewindSheet: () -> Unit,
    onReportUser: () -> Unit,
    onToggleBlockUser: () -> Unit,
    onRequestDeleteChat: () -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        DropdownMenuItem(
            text = { Text("Search in chat") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            modifier = Modifier.testTag("dm_chat_search_toggle"),
            onClick = {
                onDismiss()
                onToggleChatSearch()
            }
        )
        DropdownMenuItem(
            text = { Text("Shared media") },
            leadingIcon = { Icon(Icons.Default.PhotoLibrary, contentDescription = null) },
            onClick = {
                onDismiss()
                onOpenSharedMedia(GalleryTab.MEDIA)
            }
        )
        DropdownMenuItem(
            text = { Text(if (isPageTranslationOn) "Translate (On)" else "Translate") },
            leadingIcon = { Icon(Icons.Default.Translate, contentDescription = null) },
            modifier = Modifier.testTag("dm_header_translate_chat_item"),
            onClick = {
                onDismiss()
                onToggleTranslation(!isPageTranslationOn)
            }
        )
        if (hasPartnerBio) {
            DropdownMenuItem(
                text = { Text("Translate bio") },
                leadingIcon = { Icon(Icons.Default.Translate, contentDescription = null) },
                modifier = Modifier.testTag("dm_header_translate_bio_item"),
                onClick = {
                    onDismiss()
                    onOpenTranslateBio()
                }
            )
        }
        DropdownMenuItem(
            text = { Text(if (isPinned) "Unpin chat" else "Pin chat") },
            leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null) },
            modifier = Modifier.testTag("dm_header_pin_chat_item"),
            onClick = {
                onDismiss()
                onTogglePinChat()
            }
        )
        DropdownMenuItem(
            text = { Text(if (isArchived) "Unarchive chat" else "Archive chat") },
            leadingIcon = { Icon(if (isArchived) Icons.Default.Unarchive else Icons.Default.Archive, contentDescription = null) },
            modifier = Modifier.testTag("dm_header_archive_chat_item"),
            onClick = {
                onDismiss()
                onToggleArchiveChat()
            }
        )
        DropdownMenuItem(
            text = { Text("Chat theme & bubbles") },
            leadingIcon = { Icon(Icons.Default.Palette, contentDescription = null) },
            modifier = Modifier.testTag("dm_header_chat_theme_item"),
            onClick = {
                onDismiss()
                onOpenChatTheme()
            }
        )
        DropdownMenuItem(
            text = { Text("Wallpaper") },
            leadingIcon = { Icon(Icons.Default.Wallpaper, contentDescription = null) },
            modifier = Modifier.testTag("dm_header_wallpaper_item"),
            onClick = {
                onDismiss()
                onOpenWallpaper()
            }
        )
        DropdownMenuItem(
            text = { Text("Accent color") },
            leadingIcon = { Icon(Icons.Default.Palette, contentDescription = null) },
            onClick = {
                onDismiss()
                onOpenAccentPicker()
            }
        )
        if (chatRewindAvailable) {
            DropdownMenuItem(
                text = { Text("Rewind by date") },
                leadingIcon = { Icon(Icons.Default.History, contentDescription = null) },
                modifier = Modifier.testTag("dm_header_rewind_item"),
                onClick = {
                    onDismiss()
                    onOpenRewindSheet()
                }
            )
        }
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text("Report user") },
            leadingIcon = { Icon(Icons.Default.Flag, contentDescription = null) },
            onClick = {
                onDismiss()
                onReportUser()
            }
        )
        DropdownMenuItem(
            text = { Text(if (isPartnerBlocked) "Unblock user" else "Block user") },
            leadingIcon = { Icon(Icons.Default.Block, contentDescription = null) },
            onClick = {
                onDismiss()
                onToggleBlockUser()
            }
        )
        DropdownMenuItem(
            text = { Text("Delete chat", color = MaterialTheme.colorScheme.error) },
            leadingIcon = {
                Icon(
                    Icons.Default.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            modifier = Modifier.testTag("delete_pm_header_btn"),
            onClick = {
                onDismiss()
                onRequestDeleteChat()
            }
        )
    }
}
