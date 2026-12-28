package co.znxdnd.echotalk.ui.components.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.albums.ProfileAlbum
import co.znxdnd.echotalk.data.answers.QuestionAnswerItem
import co.znxdnd.echotalk.data.experience.ExperienceCatalog
import co.znxdnd.echotalk.data.presence.PresenceState
import co.znxdnd.echotalk.data.presence.PresenceVisibility
import co.znxdnd.echotalk.ui.components.presence.PresenceChip
import co.znxdnd.echotalk.ui.screens.settings.SettingsGroupCard
import co.znxdnd.echotalk.ui.screens.settings.SettingsRowDivider
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.activeSpecialTextPrimary
import co.znxdnd.echotalk.ui.theme.activeSpecialTextSecondary
import coil.compose.AsyncImage
import coil.request.ImageRequest

/**
 * Pure local preview of how the signed-in person's profile appears to a stranger.
 * Uses only the caller's existing settings and cached items; makes no server call.
 */
@Composable
fun WhatOthersSeeCard(
    displayName: String,
    avatarUrl: String,
    presence: PresenceState?,
    answers: List<QuestionAnswerItem>,
    albums: List<ProfileAlbum>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val primaryInk = activeSpecialTextPrimary()
    val secondaryInk = activeSpecialTextSecondary()
    val publicPresence = presence?.takeIf { it.visibility == PresenceVisibility.EVERYONE.storedValue }
    val publicAnswers = answers.filter { it.visibility == "everyone" && it.answer.isNotBlank() }
    val hiddenAnswersCount = answers.count { it.visibility != "everyone" && it.answer.isNotBlank() }
    val publicAlbums = albums.filter { it.visibility == "everyone" }
    val hiddenAlbumsCount = albums.count { it.visibility != "everyone" }

    val hiddenParts = buildList {
        if (presence != null && presence.visibility != PresenceVisibility.EVERYONE.storedValue) {
            add("status")
        }
        if (hiddenAnswersCount > 0) {
            add("$hiddenAnswersCount answer${if (hiddenAnswersCount == 1) "" else "s"}")
        }
        if (hiddenAlbumsCount > 0) {
            add("$hiddenAlbumsCount album${if (hiddenAlbumsCount == 1) "" else "s"}")
        }
    }

    val questionsById = ExperienceCatalog.profileQuestions.associateBy { it.id }

    SettingsGroupCard(
        modifier = modifier,
        tint = AuroraGlassTint.CYAN
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Visibility,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = "What others see",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = primaryInk
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (avatarUrl.isNotBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(avatarUrl)
                                .size(128)
                                .build(),
                            contentDescription = displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = secondaryInk
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = displayName.ifBlank { "Member" },
                        style = MaterialTheme.typography.titleSmall,
                        color = primaryInk
                    )
                    if (publicPresence != null) {
                        PresenceChip(state = publicPresence)
                    }
                }
            }

            if (publicAnswers.isNotEmpty()) {
                SettingsRowDivider(hasLeadingIcon = false)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    publicAnswers.forEach { ans ->
                        val qText = questionsById[ans.questionKey]?.text ?: ans.questionKey
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = qText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = secondaryInk
                                )
                                Text(
                                    text = ans.answer,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = primaryInk
                                )
                            }
                        }
                    }
                }
            }

            if (publicAlbums.isNotEmpty()) {
                Text(
                    text = "Visible albums: ${publicAlbums.joinToString(", ") { it.title }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = primaryInk
                )
            }

            Text(
                text = if (hiddenParts.isEmpty()) {
                    "All listed profile cards and albums above are visible to everyone."
                } else {
                    "Hidden from strangers: ${hiddenParts.joinToString(", ")}."
                },
                style = MaterialTheme.typography.bodySmall,
                color = secondaryInk
            )
        }
    }
}
