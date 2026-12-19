package co.znxdnd.echotalk.ui.components.milestones

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.milestones.FriendMilestoneSummary
import co.znxdnd.echotalk.data.milestones.MilestoneMath
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkPrimary
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkSecondary
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.auroraGlassBorder
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor

@Composable
fun FriendMilestoneCard(
    summary: FriendMilestoneSummary,
    onAddMemoryNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isAuroraPulse = ThemeManager.colors.isAuroraPulse
    var memoryDraft by remember { mutableStateOf("") }
    var showNoteComposer by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("friend_milestone_card"),
        shape = RoundedCornerShape(16.dp),
        color = echoAdaptiveSurfaceColor(AuroraGlassTint.VIOLET, Color(0x1A8B5CF6)),
        border = if (isAuroraPulse) auroraGlassBorder(1f, AuroraGlassTint.VIOLET) else null
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Celebration,
                    contentDescription = null,
                    tint = if (isAuroraPulse) MaterialTheme.colorScheme.primary else Color(0xFFA78BFA),
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = MilestoneMath.formatDurationLabel(summary.progress.daysTogether),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White
                    )
                    Text(
                        text = "Friends since ${summary.progress.friendsSinceFormatted}",
                        fontSize = 12.sp,
                        color = if (isAuroraPulse) AuroraPulseInkSecondary else Color.White.copy(alpha = 0.72f)
                    )
                }
                summary.progress.currentMilestoneLabel?.let { badge ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                    ) {
                        Text(
                            text = badge,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            summary.progress.nextMilestoneLabel?.let { nextLabel ->
                val daysLeft = summary.progress.daysUntilNextMilestone ?: 1
                Text(
                    text = "$daysLeft ${if (daysLeft == 1) "day" else "days"} until $nextLabel milestone",
                    fontSize = 12.sp,
                    color = if (isAuroraPulse) AuroraPulseInkSecondary else Color.White.copy(alpha = 0.78f)
                )
            }

            if (summary.memories.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    summary.memories.take(3).forEach { note ->
                        Text(
                            text = "• ${note.noteText}",
                            fontSize = 12.sp,
                            color = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
            }

            if (showNoteComposer) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = memoryDraft,
                        onValueChange = { if (it.length <= 240) memoryDraft = it },
                        placeholder = { Text("Add a memory note") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White,
                            unfocusedTextColor = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White,
                            focusedPlaceholderColor = if (isAuroraPulse) AuroraPulseInkSecondary else Color.White.copy(alpha = 0.6f),
                            unfocusedPlaceholderColor = if (isAuroraPulse) AuroraPulseInkSecondary else Color.White.copy(alpha = 0.6f),
                            focusedBorderColor = if (isAuroraPulse) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.7f),
                            unfocusedBorderColor = if (isAuroraPulse) MaterialTheme.colorScheme.outline else Color.White.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val clean = memoryDraft.trim()
                            if (clean.isNotEmpty()) {
                                onAddMemoryNote(clean)
                                memoryDraft = ""
                                showNoteComposer = false
                            }
                        },
                        enabled = memoryDraft.trim().isNotEmpty(),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Save")
                    }
                }
            } else {
                Surface(
                    onClick = { showNoteComposer = true },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isAuroraPulse) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    } else {
                        Color.White.copy(alpha = 0.12f)
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "+ Add Memory Note",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White
                        )
                    }
                }
            }
        }
    }
}
