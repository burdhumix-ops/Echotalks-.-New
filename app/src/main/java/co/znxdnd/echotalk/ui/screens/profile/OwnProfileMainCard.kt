package co.znxdnd.echotalk.ui.screens.profile

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import co.znxdnd.echotalk.R
import co.znxdnd.echotalk.companion.interaction.AnchorRole
import co.znxdnd.echotalk.companion.interaction.InteractionAnchor
import co.znxdnd.echotalk.companion.interaction.InteractiveResponseType
import co.znxdnd.echotalk.companion.interaction.registerInteractiveElement
import co.znxdnd.echotalk.companion.physics.SurfaceMaterial
import co.znxdnd.echotalk.companion.physics.SurfaceShape
import co.znxdnd.echotalk.companion.physics.registerPhysicsSurface
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.presence.PresenceState
import co.znxdnd.echotalk.premium.LazyPremiumBadge
import co.znxdnd.echotalk.ui.components.BlueTickBadge
import co.znxdnd.echotalk.ui.components.presence.PresenceChip
import co.znxdnd.echotalk.ui.components.rememberBoundedImageRequest
import co.znxdnd.echotalk.ui.components.viewportFadeIn
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import co.znxdnd.echotalk.utils.EchoHapticManager
import co.znxdnd.echotalk.utils.EchoHaptics
import co.znxdnd.echotalk.utils.getCountryFlag
import co.znxdnd.echotalk.utils.getGenderIcon
import kotlinx.coroutines.launch

@Composable
fun OwnProfileHeaderRow(
    handle: String,
    onOpenQrScanner: () -> Unit,
    onOpenVisibilitySheet: () -> Unit,
    onOpenShareSheet: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val clipboardManager = LocalClipboardManager.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Profile",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                onClick = onOpenQrScanner,
                modifier = Modifier.testTag("profile_scan_qr_button")
            ) {
                Icon(
                    imageVector = Icons.Default.QrCodeScanner,
                    contentDescription = "Scan profile QR",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onOpenVisibilitySheet,
                modifier = Modifier.testTag("profile_visibility_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Profile tab privacy",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onOpenShareSheet,
                modifier = Modifier.testTag("profile_share_sheet_button")
            ) {
                Icon(
                    imageVector = Icons.Default.QrCode2,
                    contentDescription = "Share profile QR",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                        clipboardManager.setText(AnnotatedString(handle))
                        Toast.makeText(context, "Copied $handle", Toast.LENGTH_SHORT).show()
                    }
                    .testTag("profile_copy_handle_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = handle,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = stringResource(R.string.profile_copy_handle),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OwnProfileMainCard(
    currentUser: User,
    myPresence: PresenceState,
    isShort: Boolean,
    isEditingBio: Boolean,
    editedBio: String,
    onEditedBioChange: (String) -> Unit,
    onToggleEditBio: (commitBio: Boolean) -> Unit,
    onOpenAvatarViewer: () -> Unit,
    onOpenPresencePicker: () -> Unit,
    onOpenEditProfileDialog: () -> Unit,
    onOpenSetupPreferences: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .viewportFadeIn(staggerIndex = 0, key = "profile_main_card")
            .registerPhysicsSurface(
                surfaceId = "profile_main_card_surface",
                material = SurfaceMaterial.INTERACTIVE_CARD,
                shape = SurfaceShape.RECTANGLE
            )
            .registerInteractiveElement(
                elementId = "profile_main_card_surface",
                isInteractive = true,
                isGrabbable = true,
                isPullable = true,
                isSittable = true,
                anchors = listOf(
                    InteractionAnchor("profile_card_sit", AnchorRole.SIT_SPOT, 0.5f, 0f),
                    InteractionAnchor("profile_card_hang", AnchorRole.HANG_EDGE, 0.12f, 0f),
                    InteractionAnchor("profile_card_peek", AnchorRole.PEEK_CORNER, 0.9f, 0f)
                ),
                responseType = InteractiveResponseType.ELASTIC_NUDGE,
                isSafeForAutonomousPlay = true
            )
            .clip(RoundedCornerShape(26.dp)),
        shape = RoundedCornerShape(26.dp),
        color = echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surfaceContainerHigh),
        tonalElevation = if (ThemeManager.colors.isAuroraPulse) 0.dp else 2.dp
    ) {
        Column(
            modifier = Modifier.padding(if (isShort) 12.dp else 18.dp),
            verticalArrangement = Arrangement.spacedBy(if (isShort) 8.dp else 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isShort) 8.dp else 14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(if (isShort) 48.dp else 64.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable(onClick = onOpenAvatarViewer)
                        .testTag("profile_avatar_tap_target"),
                    contentAlignment = Alignment.Center
                ) {
                    if (currentUser.avatarUrl.isNotBlank()) {
                        AsyncImage(
                            model = rememberBoundedImageRequest(
                                data = currentUser.avatarUrl,
                                width = 64.dp
                            ),
                            contentDescription = currentUser.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape)
                        )
                    } else {
                        Text(
                            text = currentUser.name.take(1).uppercase(),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = currentUser.name,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (currentUser.isVerified) {
                            BlueTickBadge(size = 16.dp)
                        }
                        LazyPremiumBadge(userId = currentUser.id)
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = currentUser.handle,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(text = "•", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "${getCountryFlag(currentUser.countryCode)} ${currentUser.country}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(text = getGenderIcon(currentUser.gender), fontSize = 12.sp)
                    }

                    Text(
                        text = formatProfileFactLine(currentUser.handle, currentUser.createdAt)
                            .ifBlank { "Age: ${currentUser.age} years" },
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("own_profile_fact_line")
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PresenceChip(
                            state = myPresence,
                            onClick = onOpenPresencePicker
                        )
                        AssistChip(
                            onClick = onOpenPresencePicker,
                            label = { Text("Set status", fontSize = 11.sp) },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            modifier = Modifier.testTag("profile_set_status_button")
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Bio / Mission",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (isEditingBio) "Done" else "Edit",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onToggleEditBio(isEditingBio) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("profile_inline_bio_toggle")
                    )
                }

                if (isEditingBio) {
                    val bioBringRequester = remember { BringIntoViewRequester() }
                    OutlinedTextField(
                        value = editedBio,
                        onValueChange = onEditedBioChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .bringIntoViewRequester(bioBringRequester)
                            .onFocusChanged {
                                if (it.isFocused) {
                                    scope.launch { bioBringRequester.bringIntoView() }
                                }
                            },
                        shape = RoundedCornerShape(10.dp),
                        singleLine = false
                    )
                } else {
                    Text(
                        text = currentUser.bio.ifBlank { "Active EchoTalk participant & sound enthusiast." },
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 16.sp
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = onOpenEditProfileDialog,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("profile_edit_suite_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Edit Profile Suite (Photos, Banners, Audio)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = {
                        EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                        val shareText = "Join me on EchoTalks! Find me at ${currentUser.handle} (${currentUser.name})."
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "EchoTalks Invite")
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(sendIntent, "Share EchoTalks Profile"))
                        }.onFailure {
                            clipboardManager.setText(AnnotatedString(shareText))
                            Toast.makeText(context, "Invite copied to clipboard", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("profile_share_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.profile_share_invite),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                OutlinedButton(
                    onClick = {
                        EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                        onOpenSetupPreferences()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("profile_setup_preferences_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.profile_setup_preferences),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
