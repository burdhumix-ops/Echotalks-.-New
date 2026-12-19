package co.znxdnd.echotalk.ui.screens.guide

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Set this to the public account-deletion web page before release. When empty, the button is hidden. */
const val ACCOUNT_DELETION_WEB_URL = ""

private data class PrivacySection(val title: String, val points: List<String>)

private val privacySections = listOf(
    PrivacySection(
        "EchoTalks is for adults",
        listOf("You must be 18 or older to create an account and use EchoTalks.")
    ),
    PrivacySection(
        "What the app stores",
        listOf(
            "Your account details, the profile information you add, and the messages you send.",
            "Preferences you set in My preferences are saved on this device only."
        )
    ),
    PrivacySection(
        "Your controls",
        listOf(
            "Choose whether you appear in Discover, using Ghost Mode.",
            "Choose who can send you message requests, and turn incoming calls on or off in Settings.",
            "Turn read receipts and typing indicators on or off."
        )
    ),
    PrivacySection(
        "Reporting and blocking",
        listOf(
            "You can report a person or a message. Reports are reviewed by the EchoTalks team.",
            "Blocking stops a person from messaging or calling you and hides them from Discover."
        )
    ),
    PrivacySection(
        "Deleting your account",
        listOf("You can delete your account from Settings. Deleting removes your account and its data.")
    )
)

@Composable
fun PrivacySafetyScreen() {
    val uriHandler = LocalUriHandler.current
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(privacySections, key = { it.title }) { section ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = section.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    section.points.forEach { point ->
                        Text(
                            text = "• $point",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
        if (ACCOUNT_DELETION_WEB_URL.isNotBlank()) {
            item {
                OutlinedButton(
                    onClick = { uriHandler.openUri(ACCOUNT_DELETION_WEB_URL) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("privacy_delete_web_button")
                ) {
                    Text("Delete account on the web")
                }
            }
        }
    }
}
