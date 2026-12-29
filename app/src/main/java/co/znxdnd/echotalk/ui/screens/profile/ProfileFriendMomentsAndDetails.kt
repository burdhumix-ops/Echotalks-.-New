package co.znxdnd.echotalk.ui.screens.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.ui.components.EchoGlassBottomSheet
import java.util.Calendar
import java.util.Locale

/** Pure helpers for Sections 16 & 17 (friend moments, chips, badges, translate bio). */
object ProfileDetailRules {
    const val MAX_MILESTONES = 3
    const val MAX_CHIPS = 6
    const val MAX_ANSWERS = 5

    fun weatherWord(state: String?): String? = when (state?.trim()?.lowercase()) {
        "sunny", "bright", "warm" -> "Warm"
        "clear", "calm" -> "Calm"
        "breezy", "light" -> "Breezy"
        "quiet", "mist", "fog" -> "Quiet"
        "rainy", "soft_rain" -> "Soft rain"
        else -> state?.trim()?.takeIf { it.isNotBlank() }?.replaceFirstChar { it.uppercase() }
    }

    fun weatherExplanation(label: String): String =
        "Your friendship currently feels $label based on how recently you have stayed in touch."

    fun memberSinceYearChip(createdAtMillis: Long?, nowMillis: Long = System.currentTimeMillis()): String? {
        if (createdAtMillis == null || createdAtMillis <= 0L) return null
        val oneYearMs = 365L * 24L * 60L * 60L * 1000L
        if (nowMillis - createdAtMillis < oneYearMs) return null
        val cal = Calendar.getInstance().apply { timeInMillis = createdAtMillis }
        return "Member since ${cal.get(Calendar.YEAR)}"
    }

    fun shouldOfferBioTranslation(bio: String, bioLanguageCode: String?, viewerLanguageCode: String): Boolean {
        if (bio.isBlank() || bioLanguageCode.isNullOrBlank()) return false
        return !bioLanguageCode.trim().lowercase(Locale.ROOT)
            .startsWith(viewerLanguageCode.trim().lowercase(Locale.ROOT).take(2))
    }

    fun <T> capAnswers(items: List<T>): List<T> = items.take(MAX_ANSWERS)
}

/** Label-only friendship weather chip + explanation sheet on tap (Section 16.1). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendshipWeatherChip(
    enabledForBoth: Boolean,
    weatherState: String?,
    modifier: Modifier = Modifier
) {
    if (!enabledForBoth) return
    val label = ProfileDetailRules.weatherWord(weatherState) ?: return
    var showExplain by remember { mutableStateOf(false) }

    AssistChip(
        onClick = { showExplain = true },
        label = { Text(label) },
        modifier = modifier.heightIn(min = 48.dp).testTag("friendship_weather_chip")
    )

    if (showExplain) {
        EchoGlassBottomSheet(onDismissRequest = { showExplain = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp).testTag("friendship_weather_sheet"),
                verticalArrangement = Arrangement.spacedBy(ProfileUiTokens.Space8)
            ) {
                Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(ProfileDetailRules.weatherExplanation(label), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Up to 3 milestone chips shown only to friends (Section 16.2). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MilestoneChipsRow(
    isFriend: Boolean,
    milestones: List<String>,
    modifier: Modifier = Modifier
) {
    if (!isFriend || milestones.isEmpty()) return
    FlowRow(
        modifier = modifier.fillMaxWidth().testTag("milestone_chips_row"),
        horizontalArrangement = Arrangement.spacedBy(ProfileUiTokens.Space8),
        verticalArrangement = Arrangement.spacedBy(ProfileUiTokens.Space4)
    ) {
        milestones.take(ProfileDetailRules.MAX_MILESTONES).forEach { label ->
            AssistChip(onClick = {}, label = { Text(label) }, modifier = Modifier.heightIn(min = 48.dp))
        }
    }
}

/** Viewer-only "Memories with <name>" row opening existing memories list (Section 16.3). */
@Composable
fun FriendMemoriesRow(
    friendName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = ProfileUiTokens.CardShape,
        color = profileCardContainerColor(),
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick).testTag("friend_memories_row")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = ProfileUiTokens.Space16, vertical = ProfileUiTokens.Space12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ProfileUiTokens.Space12)
        ) {
            Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Memories with $friendName", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Shared mood board button shown when a mood board exists between you (Section 16.4). */
@Composable
fun SharedMoodBoardButton(hasMoodBoard: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    if (!hasMoodBoard) return
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp).testTag("open_mood_board_btn")
    ) {
        Text("Open mood board")
    }
}

/** "Listening together" chip shown when a shared queue exists between you (Section 16.6). */
@Composable
fun ListeningTogetherChip(hasSharedQueue: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    if (!hasSharedQueue) return
    AssistChip(
        onClick = onClick,
        leadingIcon = { Icon(Icons.Default.Headphones, contentDescription = null, modifier = Modifier.size(18.dp)) },
        label = { Text("Listening together") },
        modifier = modifier.heightIn(min = 48.dp).testTag("listening_together_chip")
    )
}

/** Up to 6 wrapping chips with optional country flag + language codes (Section 17.2). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InterestsAndLanguagesChips(
    countryFlag: String?,
    countryLabel: String?,
    languageCodes: List<String>,
    interests: List<String>,
    modifier: Modifier = Modifier
) {
    val chips = buildList {
        if (!countryLabel.isNullOrBlank()) add(listOfNotNull(countryFlag?.takeIf { it.isNotBlank() }, countryLabel).joinToString(" "))
        languageCodes.forEach { if (it.isNotBlank()) add(it.uppercase(Locale.ROOT)) }
        interests.forEach { if (it.isNotBlank()) add(it) }
    }.take(ProfileDetailRules.MAX_CHIPS)
    if (chips.isEmpty()) return
    FlowRow(
        modifier = modifier.fillMaxWidth().testTag("profile_language_chips"),
        horizontalArrangement = Arrangement.spacedBy(ProfileUiTokens.Space8),
        verticalArrangement = Arrangement.spacedBy(ProfileUiTokens.Space4)
    ) {
        chips.forEach { chipText ->
            AssistChip(onClick = {}, label = { Text(chipText) }, modifier = Modifier.heightIn(min = 48.dp))
        }
    }
}

/** Badges row: verified, visible premium badge, and "Member since <year>" (Section 17.3). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileBadgesRow(
    isVerified: Boolean,
    showPremiumBadge: Boolean,
    createdAtMillis: Long?,
    modifier: Modifier = Modifier
) {
    val memberSince = ProfileDetailRules.memberSinceYearChip(createdAtMillis)
    if (!isVerified && !showPremiumBadge && memberSince == null) return
    FlowRow(
        modifier = modifier.fillMaxWidth().testTag("profile_badges_row"),
        horizontalArrangement = Arrangement.spacedBy(ProfileUiTokens.Space8),
        verticalArrangement = Arrangement.spacedBy(ProfileUiTokens.Space4)
    ) {
        if (isVerified) {
            AssistChip(
                onClick = {},
                leadingIcon = { Icon(Icons.Default.Verified, contentDescription = "Verified", modifier = Modifier.size(16.dp)) },
                label = { Text("Verified") },
                modifier = Modifier.heightIn(min = 48.dp)
            )
        }
        if (showPremiumBadge) {
            AssistChip(
                onClick = {},
                leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = "Premium", modifier = Modifier.size(16.dp)) },
                label = { Text("Premium") },
                modifier = Modifier.heightIn(min = 48.dp)
            )
        }
        if (memberSince != null) {
            AssistChip(onClick = {}, label = { Text(memberSince) }, modifier = Modifier.heightIn(min = 48.dp))
        }
    }
}

/** Translate bio trigger under the bio using existing translation route & quota (Section 17.4). */
@Composable
fun TranslateBioRow(
    visible: Boolean,
    translatedText: String?,
    quotaMessage: String?,
    onTranslate: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!visible) return
    Column(modifier = modifier.fillMaxWidth().testTag("translate_bio_row"), verticalArrangement = Arrangement.spacedBy(ProfileUiTokens.Space4)) {
        TextButton(onClick = onTranslate, modifier = Modifier.heightIn(min = 48.dp).testTag("translate_bio_btn")) {
            Icon(Icons.Default.Translate, contentDescription = null, modifier = Modifier.size(16.dp))
            Text("Translate", modifier = Modifier.padding(start = ProfileUiTokens.Space4))
        }
        if (!translatedText.isNullOrBlank()) {
            Text(translatedText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!quotaMessage.isNullOrBlank()) {
            Text(quotaMessage, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
