package co.znxdnd.echotalk.ui.screens.dms

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import co.znxdnd.echotalk.data.chat.BubbleStyle
import co.znxdnd.echotalk.data.chat.ChatAppearanceConfig
import co.znxdnd.echotalk.data.chat.ChatAppearanceStore
import co.znxdnd.echotalk.data.chat.ChatDensity
import co.znxdnd.echotalk.data.chat.ChatTextSizeOption
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import co.znxdnd.echotalk.data.repository.ChatBackgroundPreset
import co.znxdnd.echotalk.ui.screens.BubbleAccent
import co.znxdnd.echotalk.ui.screens.profile.ProfileBioTranslationHelper
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.auroraGlassBorder
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import kotlinx.coroutines.launch

@Composable
fun DmChatThemeDialog(
    chatBackground: ChatBackgroundPreset,
    chatAppearance: ChatAppearanceConfig,
    personalizationManager: PersonalizationManager,
    onOpenWallpaperPicker: () -> Unit,
    onThemeUpdated: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appearanceStore = remember(context) { ChatAppearanceStore.getInstance(context) }
    val pConfig by personalizationManager.config.collectAsState()
    val currentColor = if (pConfig.hasCustomDmBubbleColor) {
        pConfig.personalDmBubbleColor
    } else {
        MaterialTheme.colorScheme.primary
    }
    var draftAppearance by remember(chatAppearance) { mutableStateOf(chatAppearance) }
    val isAuroraDialog = ThemeManager.colors.isAuroraPulse

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .testTag("dm_chat_theme_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG),
            border = if (isAuroraDialog) auroraGlassBorder(1f, AuroraGlassTint.DIALOG) else null,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Chat Theme & Appearance",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Bubble accent, shape, density, text size & wallpaper",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("dm_chat_theme_close_btn")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close theme settings")
                    }
                }

                // 1. Bubble color accent
                Text(
                    text = "Bubble Accent",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BubbleAccent.entries.forEach { accent ->
                        val selected = pConfig.hasCustomDmBubbleColor && currentColor == accent.color
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) accent.color.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = if (selected) 1.5.dp else 0.dp,
                                    color = if (selected) accent.color else Color.Transparent,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    personalizationManager.setPersonalDmBubbleColor(accent.color)
                                    onThemeUpdated("Bubble accent: ${accent.title}")
                                }
                                .testTag("dm_theme_accent_${accent.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(accent.color),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                                Text(accent.title, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }

                // 2. Bubble shape
                Text(
                    text = "Bubble Shape",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BubbleStyle.entries.forEach { style ->
                        FilterChip(
                            selected = draftAppearance.bubbleStyle == style.wire,
                            onClick = {
                                val next = draftAppearance.copy(bubbleStyle = style.wire)
                                draftAppearance = next
                                scope.launch { appearanceStore.saveLocal(next) }
                                onThemeUpdated("Bubble style: ${style.label}")
                            },
                            label = { Text(style.label, fontSize = 12.sp) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("dm_theme_style_${style.wire}")
                        )
                    }
                }

                // 3. Message density
                Text(
                    text = "Message Density",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChatDensity.entries.forEach { density ->
                        FilterChip(
                            selected = draftAppearance.density == density.wire,
                            onClick = {
                                val next = draftAppearance.copy(density = density.wire)
                                draftAppearance = next
                                scope.launch { appearanceStore.saveLocal(next) }
                                onThemeUpdated("Chat density: ${density.label}")
                            },
                            label = { Text(density.label, fontSize = 12.sp) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("dm_theme_density_${density.wire}")
                        )
                    }
                }

                // 4. Text size
                Text(
                    text = "Text Size",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChatTextSizeOption.entries.forEach { opt ->
                        FilterChip(
                            selected = draftAppearance.textSize == opt.wire,
                            onClick = {
                                val next = draftAppearance.copy(textSize = opt.wire)
                                draftAppearance = next
                                scope.launch { appearanceStore.saveLocal(next) }
                                onThemeUpdated("Text size: ${opt.label}")
                            },
                            label = { Text(opt.label, fontSize = 12.sp) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("dm_theme_text_size_${opt.wire}")
                        )
                    }
                }

                // 5. Wallpaper shortcut
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenWallpaperPicker()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("dm_theme_open_wallpaper_btn"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.Wallpaper, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Wallpaper: ${chatBackground.displayName}", fontWeight = FontWeight.SemiBold)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Done")
                    }
                }
            }
        }
    }
}

@Composable
fun DmPartnerBioTranslateDialog(
    partner: User,
    onOpenProfile: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var translatedBio by remember(partner.id, partner.bio) { mutableStateOf<String?>(null) }
    var translationStatus by remember(partner.id, partner.bio) { mutableStateOf<String?>(null) }

    LaunchedEffect(partner.id, partner.bio) {
        if (partner.bio.isNotBlank() && translatedBio == null) {
            translationStatus = "Translating..."
            val outcome = ProfileBioTranslationHelper.translateBio(context, partner.bio)
            translatedBio = outcome.translatedText
            translationStatus = outcome.statusMessage
        }
    }

    val isAuroraDialog = ThemeManager.colors.isAuroraPulse
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .testTag("dm_partner_bio_translate_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG),
            border = if (isAuroraDialog) auroraGlassBorder(1f, AuroraGlassTint.DIALOG) else null,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "${partner.name}'s Bio",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close bio dialog")
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Original", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(
                            text = partner.bio.ifBlank { "No bio added yet." },
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (!translationStatus.isNullOrBlank()) {
                    Text(
                        text = translationStatus.orEmpty(),
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("dm_bio_translation_status")
                    )
                }

                if (!translatedBio.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth().testTag("dm_bio_translated_card")
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Translated", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = translatedBio.orEmpty(),
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    TextButton(
                        onClick = {
                            onDismiss()
                            onOpenProfile()
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("View Profile")
                    }
                    Button(
                        enabled = partner.bio.isNotBlank(),
                        onClick = {
                            scope.launch {
                                translationStatus = "Translating..."
                                val outcome = ProfileBioTranslationHelper.translateBio(context, partner.bio)
                                translatedBio = outcome.translatedText
                                translationStatus = outcome.statusMessage
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("dm_bio_retranslate_btn")
                    ) {
                        Text(if (translatedBio != null) "Retranslate" else "Translate bio")
                    }
                }
            }
        }
    }
}
