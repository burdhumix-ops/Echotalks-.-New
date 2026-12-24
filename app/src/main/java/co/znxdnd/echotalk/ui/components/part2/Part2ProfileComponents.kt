package co.znxdnd.echotalk.ui.components.part2

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.ui.design.EChip
import co.znxdnd.echotalk.ui.design.EPrimaryButton
import co.znxdnd.echotalk.ui.design.Spacing
import co.znxdnd.echotalk.ui.design.TouchTarget

fun Modifier.profileTextScrim(): Modifier = this.background(
    Brush.verticalGradient(listOf(Color.Transparent, Color(0xD9000000)))
)

const val BIO_EXPAND_THRESHOLD = 140
const val BIO_COLLAPSED_MAX_LINES = 3

@Composable
fun ProfileEditorScreen(
    canSave: Boolean,
    onSave: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Scaffold(
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                modifier = Modifier
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                EPrimaryButton(
                    text = "Save",
                    onClick = onSave,
                    enabled = canSave,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Spacing.l)
                )
            }
        }
    ) { inner ->
        Column(
            modifier = Modifier
                .padding(inner)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
            content = content
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileActionRow(
    onMessage: () -> Unit,
    onLike: () -> Unit,
    onGift: () -> Unit,
    onRequest: () -> Unit,
    onMore: () -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.s)
    ) {
        EPrimaryButton(text = "Message", onClick = onMessage)
        EChip(label = "Like", onClick = onLike)
        EChip(label = "Gift", onClick = onGift)
        EChip(label = "Request", onClick = onRequest)
        EChip(label = "More", onClick = onMore)
    }
}

@Composable
fun BioText(bio: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column {
        Text(
            text = bio,
            color = color,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = if (expanded) Int.MAX_VALUE else BIO_COLLAPSED_MAX_LINES,
            overflow = TextOverflow.Ellipsis
        )
        if (bio.length > BIO_EXPAND_THRESHOLD) {
            TextButton(
                onClick = { expanded = !expanded },
                modifier = Modifier.heightIn(min = TouchTarget.min)
            ) {
                Text(if (expanded) "Show less" else "Read more", color = color)
            }
        }
    }
}
