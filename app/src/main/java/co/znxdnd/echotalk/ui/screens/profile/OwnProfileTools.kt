package co.znxdnd.echotalk.ui.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.ui.components.EchoGlassBottomSheet
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

enum class ProfileVisibilityOption(val key: String, val label: String) {
    EVERYONE("everyone", "Everyone"),
    FRIENDS("friends", "Friends"),
    ONLY_ME("only_me", "Only me");

    companion object {
        fun fromKey(raw: String?): ProfileVisibilityOption =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: EVERYONE
    }
}

sealed interface TabSettingsSaveState {
    data object Idle : TabSettingsSaveState
    data object Saving : TabSettingsSaveState
    data object Saved : TabSettingsSaveState
    data class Failed(val message: String) : TabSettingsSaveState
}

/** Pure rules for validating and building `profiles.profile_tab_settings` payloads. */
object ProfileTabVisibilityRules {
    val MAIN_TAB_CHOICES: List<ProfileTabKind> = listOf(
        ProfileTabKind.PHOTOS,
        ProfileTabKind.MOMENTS,
        ProfileTabKind.MUSIC
    )

    fun normalize(settings: ProfileTabSettings): ProfileTabSettings {
        val chosenMain = ProfileTabKind.fromKey(settings.mainTab)
        val safeMain = if (chosenMain in MAIN_TAB_CHOICES) chosenMain else ProfileTabKind.PHOTOS
        return ProfileTabSettings(
            mainTab = safeMain.key,
            momentsVisibility = ProfileVisibilityOption.fromKey(settings.momentsVisibility).key,
            photosVisibility = ProfileVisibilityOption.fromKey(settings.photosVisibility).key,
            musicVisibility = ProfileVisibilityOption.fromKey(settings.musicVisibility).key
        )
    }

    fun canViewerSee(
        visibilityKey: String,
        isOwner: Boolean,
        isFriend: Boolean,
        previewAsOthers: Boolean = false
    ): Boolean {
        val effectiveOwner = isOwner && !previewAsOthers
        return when (ProfileVisibilityOption.fromKey(visibilityKey)) {
            ProfileVisibilityOption.EVERYONE -> true
            ProfileVisibilityOption.FRIENDS -> effectiveOwner || isFriend
            ProfileVisibilityOption.ONLY_ME -> effectiveOwner
        }
    }

    fun toJson(settings: ProfileTabSettings) = buildJsonObject {
        val safe = normalize(settings)
        put("main_tab", safe.mainTab)
        put("moments_visibility", safe.momentsVisibility)
        put("photos_visibility", safe.photosVisibility)
        put("music_visibility", safe.musicVisibility)
    }
}

/** Calls verified RPC `set_profile_tab_settings(p_settings jsonb)`. Never logs user IDs. */
suspend fun setProfileTabSettingsRpc(settings: ProfileTabSettings): Result<ProfileTabSettings> = runCatching {
    val safe = ProfileTabVisibilityRules.normalize(settings)
    val client = SupabaseClientProvider.getClientOrNull()
        ?: error("Unable to save profile visibility while offline.")
    val params = buildJsonObject {
        put("p_settings", ProfileTabVisibilityRules.toJson(safe))
    }
    client.postgrest.rpc("set_profile_tab_settings", params)
    safe
}

/**
 * Own-profile visibility & main-tab chooser sheet.
 * Saves via `set_profile_tab_settings(p_settings jsonb)` and reports Idle/Saving/Saved/Failed.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileVisibilitySheet(
    initialSettings: ProfileTabSettings,
    onSaved: (ProfileTabSettings) -> Unit,
    onDismiss: () -> Unit,
    saver: suspend (ProfileTabSettings) -> Result<ProfileTabSettings> = ::setProfileTabSettingsRpc
) {
    var draft by remember(initialSettings) {
        mutableStateOf(ProfileTabVisibilityRules.normalize(initialSettings))
    }
    var saveState by remember { mutableStateOf<TabSettingsSaveState>(TabSettingsSaveState.Idle) }
    val scope = rememberCoroutineScope()

    EchoGlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .testTag("profile_visibility_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Profile tabs & privacy",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Main tab",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProfileTabVisibilityRules.MAIN_TAB_CHOICES.forEach { tab ->
                        FilterChip(
                            selected = draft.mainTab == tab.key,
                            onClick = {
                                draft = draft.copy(mainTab = tab.key)
                                saveState = TabSettingsSaveState.Idle
                            },
                            label = { Text(tab.label) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("visibility_main_tab_${tab.key}")
                        )
                    }
                }
            }

            VisibilityChoiceRow(
                title = "Moments",
                selectedKey = draft.momentsVisibility,
                tagPrefix = "visibility_moments",
                onSelect = {
                    draft = draft.copy(momentsVisibility = it)
                    saveState = TabSettingsSaveState.Idle
                }
            )
            VisibilityChoiceRow(
                title = "Photos",
                selectedKey = draft.photosVisibility,
                tagPrefix = "visibility_photos",
                onSelect = {
                    draft = draft.copy(photosVisibility = it)
                    saveState = TabSettingsSaveState.Idle
                }
            )
            VisibilityChoiceRow(
                title = "Music",
                selectedKey = draft.musicVisibility,
                tagPrefix = "visibility_music",
                onSelect = {
                    draft = draft.copy(musicVisibility = it)
                    saveState = TabSettingsSaveState.Idle
                }
            )

            val ctx = androidx.compose.ui.platform.LocalContext.current
            var autoplayEnabled by remember { mutableStateOf(ProfileOptionalPreferences.isProfileSongAutoplayEnabled(ctx)) }
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Play my profile song when someone opens my profile",
                    fontSize = 13.5.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = autoplayEnabled,
                    onCheckedChange = { enabled ->
                        autoplayEnabled = enabled
                        ProfileOptionalPreferences.setProfileSongAutoplayEnabled(ctx, enabled)
                    },
                    modifier = Modifier.testTag("switch_profile_song_autoplay")
                )
            }

            when (val st = saveState) {
                is TabSettingsSaveState.Saved -> Text(
                    text = "Saved",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("profile_visibility_saved_label")
                )
                is TabSettingsSaveState.Failed -> Text(
                    text = st.message,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("profile_visibility_error_label")
                )
                else -> Unit
            }

            Button(
                onClick = {
                    if (saveState is TabSettingsSaveState.Saving) return@Button
                    saveState = TabSettingsSaveState.Saving
                    scope.launch {
                        saver(draft).fold(
                            onSuccess = { saved ->
                                saveState = TabSettingsSaveState.Saved
                                onSaved(saved)
                            },
                            onFailure = { err ->
                                saveState = TabSettingsSaveState.Failed(
                                    err.message?.takeIf { it.isNotBlank() } ?: "Could not save profile settings."
                                )
                            }
                        )
                    }
                },
                enabled = saveState !is TabSettingsSaveState.Saving,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("profile_visibility_save_btn")
            ) {
                if (saveState is TabSettingsSaveState.Saving) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text("Save changes")
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VisibilityChoiceRow(
    title: String,
    selectedKey: String,
    tagPrefix: String,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProfileVisibilityOption.entries.forEach { option ->
                FilterChip(
                    selected = ProfileVisibilityOption.fromKey(selectedKey) == option,
                    onClick = { onSelect(option.key) },
                    label = { Text(option.label) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}_${option.key}")
                )
            }
        }
    }
}

/** Pure local toggle bar letting the owner preview their profile as others see it. Zero writes. */
@Composable
fun PreviewAsOthersBar(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("preview_as_others_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (enabled) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (enabled) "Previewing as others" else "Preview as others",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (enabled) {
                    Text(
                        text = "Only-me and friends-only items are hidden in this preview.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                modifier = Modifier.testTag("preview_as_others_switch")
            )
        }
    }
}

/** Shortcut button to open Saved Messages directly from the owner's profile. */
@Composable
fun SavedMessagesShortcutButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag("saved_messages_shortcut_btn")
    ) {
        Icon(Icons.Default.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text("Saved")
    }
}
