package co.znxdnd.echotalk.ui.components.part6

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.companion.identity.CompanionIdentity
import co.znxdnd.echotalk.companion.story.AidenStage
import co.znxdnd.echotalk.companion.story.AidenStory
import co.znxdnd.echotalk.companion.story.AidenStoryStore
import co.znxdnd.echotalk.data.local.EchoSettings
import co.znxdnd.echotalk.data.local.SettingsDataStore
import co.znxdnd.echotalk.ui.screens.settings.SettingsGroupCard
import co.znxdnd.echotalk.ui.screens.settings.SettingsGroupedSwitchRow
import co.znxdnd.echotalk.ui.screens.settings.SettingsRowDivider
import co.znxdnd.echotalk.ui.screens.settings.SettingsSectionTitle
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import kotlinx.coroutines.launch

/**
 * Character settings controls for the optional 3D Aiden mode and story growth preference.
 * Both switches are off by default; "Keep Kid Aiden" only pauses growth before it happens.
 */
@Composable
fun Aiden3DSettingsCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dataStore = remember(context) { SettingsDataStore.getInstance(context) }
    val storyStore = remember(context) { AidenStoryStore.getInstance(context) }
    val settings by dataStore.settingsFlow.collectAsState(initial = EchoSettings())

    val currentStage = AidenStory.stageFor(
        startedAtMillis = settings.aidenStoryStartedAtMillis,
        nowMillis = System.currentTimeMillis(),
        grownAlready = settings.aidenGrownAlready,
        keepKid = settings.keepKidAiden
    )

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SettingsSectionTitle(title = "3D Model & Growth")
        SettingsGroupCard(tint = AuroraGlassTint.VIOLET) {
            SettingsGroupedSwitchRow(
                title = "Use 3D ${CompanionIdentity.DISPLAY_NAME}",
                subtitle = "Switch between the 2D companion and the 3D model",
                checked = settings.use3DAiden,
                onCheckedChange = { enabled ->
                    scope.launch {
                        val now = System.currentTimeMillis()
                        dataStore.updateUse3DAiden(enabled, now)
                        if (enabled && settings.aidenStoryStartedAtMillis <= 0L) {
                            storyStore.syncToAccount(
                                startedAtMillis = now,
                                grownAlready = settings.aidenGrownAlready,
                                keepKid = settings.keepKidAiden
                            )
                        }
                    }
                },
                switchTestTag = "switch_use_3d_aiden"
            )
            SettingsRowDivider(hasLeadingIcon = false)
            SettingsGroupedSwitchRow(
                title = "Keep Kid ${CompanionIdentity.DISPLAY_NAME}",
                subtitle = if (settings.aidenGrownAlready) {
                    "${CompanionIdentity.DISPLAY_NAME} has already grown into the adult form"
                } else {
                    "Pauses the 60-day story growth clock (current: ${if (currentStage == AidenStage.KID) "Kid" else "Adult"})"
                },
                checked = settings.keepKidAiden,
                enabled = !settings.aidenGrownAlready,
                onCheckedChange = { keepKid ->
                    scope.launch {
                        dataStore.updateKeepKidAiden(keepKid)
                        storyStore.syncToAccount(
                            startedAtMillis = settings.aidenStoryStartedAtMillis,
                            grownAlready = settings.aidenGrownAlready,
                            keepKid = keepKid
                        )
                    }
                },
                switchTestTag = "switch_keep_kid_aiden"
            )
            SettingsRowDivider(hasLeadingIcon = false)
            val aidenVisitorState = remember {
                androidx.compose.runtime.mutableStateOf(
                    co.znxdnd.echotalk.ui.screens.profile.ProfileOptionalPreferences.isAidenNoticesVisitorsEnabled(context)
                )
            }
            SettingsGroupedSwitchRow(
                title = "${CompanionIdentity.DISPLAY_NAME} notices visitors",
                subtitle = "Give a single calm glance when a friend opens your profile",
                checked = aidenVisitorState.value,
                onCheckedChange = { enabled ->
                    aidenVisitorState.value = enabled
                    co.znxdnd.echotalk.ui.screens.profile.ProfileOptionalPreferences.setAidenNoticesVisitorsEnabled(context, enabled)
                },
                switchTestTag = "switch_aiden_notices_visitors"
            )
        }
    }
}
