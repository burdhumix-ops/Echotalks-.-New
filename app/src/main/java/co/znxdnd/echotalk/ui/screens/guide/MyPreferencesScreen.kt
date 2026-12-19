package co.znxdnd.echotalk.ui.screens.guide

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.experience.ExperienceCatalog
import co.znxdnd.echotalk.data.experience.ExperienceStore
import co.znxdnd.echotalk.data.experience.ProfileQuestion

@Composable
fun MyPreferencesScreen() {
    val state by ExperienceStore.state.collectAsState()
    val languages = remember { ExperienceCatalog.languages() }
    var showClearDialog by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {

        item { SectionTitle("Languages (${state.languages.size} of ${ExperienceStore.MAX_LANGUAGES})") }
        items(languages, key = { "lang_${it.id}" }) { option ->
            OptionRow(
                label = option.label,
                checked = option.id in state.languages,
                testTag = "prefs_language_${option.id}"
            ) { ExperienceStore.toggleLanguage(option.id) }
        }

        item { SectionTitle("Interests (${state.interests.size} of ${ExperienceStore.MAX_INTERESTS})") }
        item {
            DiscoverMatchingCard(
                shareInterests = state.shareInterestsForDiscovery,
                discoverable = state.discoverable,
                onShareInterestsChanged = { ExperienceStore.setShareInterestsForDiscovery(it) },
                onDiscoverableChanged = { ExperienceStore.setDiscoverable(it) }
            )
        }
        items(ExperienceCatalog.interests, key = { "interest_${it.id}" }) { option ->
            OptionRow(
                label = option.label,
                checked = option.id in state.interests,
                testTag = "prefs_interest_${option.id}"
            ) { ExperienceStore.toggleInterest(option.id) }
        }

        item { SectionTitle("Conversation styles") }
        items(ExperienceCatalog.conversationStyles, key = { "style_${it.id}" }) { option ->
            OptionRow(
                label = option.label,
                checked = option.id in state.conversationStyles,
                testTag = "prefs_style_${option.id}"
            ) { ExperienceStore.toggleConversationStyle(option.id) }
        }

        // Space reserved for the next preference card

        item { SectionTitle("Profile questions") }
        item {
            Text(
                text = "These answers appear on your profile, according to each card's visibility.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(ExperienceCatalog.profileQuestions, key = { "question_${it.id}" }) { question ->
            QuestionCard(question = question, initial = state.answers[question.id].orEmpty())
        }

        item {
            Text(
                text = "Everything on this screen is saved on this device.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        item {
            OutlinedButton(
                onClick = { showClearDialog = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("prefs_clear_button")
            ) {
                Text("Clear my preferences")
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear my preferences?") },
            text = {
                Text("This removes your languages, interests, conversation styles, quiet hours and profile answers from this device.")
            },
            confirmButton = {
                TextButton(onClick = {
                    ExperienceStore.clearAll()
                    showClearDialog = false
                }) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp)
    )
}

@Composable
private fun OptionRow(label: String, checked: Boolean, testTag: String, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Checkbox, onClick = onToggle)
            .testTag(testTag)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = label, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun QuestionCard(question: ProfileQuestion, initial: String) {
    var draft by rememberSaveable(question.id) { mutableStateOf(initial) }
    var saved by rememberSaveable(question.id) { mutableStateOf(true) }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = question.text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = draft,
                onValueChange = {
                    if (it.length <= ExperienceStore.MAX_ANSWER_LENGTH) {
                        draft = it
                        saved = false
                    }
                },
                modifier = Modifier.fillMaxWidth().testTag("prefs_answer_${question.id}"),
                minLines = 2,
                maxLines = 5,
                shape = RoundedCornerShape(12.dp),
                supportingText = { Text("${draft.length} / ${ExperienceStore.MAX_ANSWER_LENGTH}") }
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(
                    onClick = {
                        ExperienceStore.saveAnswer(question.id, draft)
                        saved = true
                    },
                    enabled = !saved,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("prefs_answer_save_${question.id}")
                ) {
                    Text(if (saved) "Saved" else "Save")
                }
            }
        }
    }
}

@Composable
private fun DiscoverMatchingCard(
    shareInterests: Boolean,
    discoverable: Boolean,
    onShareInterestsChanged: (Boolean) -> Unit,
    onDiscoverableChanged: (Boolean) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { onShareInterestsChanged(!shareInterests) }
                    .testTag("prefs_share_interests_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                ) {
                    Text(
                        text = "Use my interests for Discover",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Off by default. When on, only shared interests, languages and styles help match you with people.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = shareInterests,
                    onCheckedChange = onShareInterestsChanged,
                    modifier = Modifier.testTag("prefs_share_interests_switch")
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { onDiscoverableChanged(!discoverable) }
                    .testTag("prefs_discoverable_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                ) {
                    Text(
                        text = "Show me in Discover",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "When this is off, people won't see you in Discover. You can still message and be messaged.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = discoverable,
                    onCheckedChange = onDiscoverableChanged,
                    modifier = Modifier.testTag("prefs_discoverable_switch")
                )
            }
        }
    }
}
