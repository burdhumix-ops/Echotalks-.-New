package co.znxdnd.echotalk.ui.screens.guide

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class HelpCategory(val label: String) {
    ACCOUNT("Account"),
    SIGN_IN("Sign in"),
    VERIFICATION("Verification"),
    RECOVERY("Password"),
    DISCOVERY("Discovery"),
    MESSAGES("Messages"),
    ROOMS("Rooms"),
    CALLS("Calls"),
    NOTIFICATIONS("Notifications"),
    PRIVACY("Privacy"),
    SAFETY("Safety")
}

data class HelpItem(val category: HelpCategory, val question: String, val answer: String)

object HelpCatalog {
    val items: List<HelpItem> = listOf(
        HelpItem(HelpCategory.ACCOUNT, "How do I create an account?",
            "Sign up with your email and a password. We send a 6-digit code to your email. Type the code in EchoTalks to finish. You don't need to open a web page."),
        HelpItem(HelpCategory.ACCOUNT, "Who can use EchoTalks?",
            "EchoTalks is for adults aged 18 and over only."),
        HelpItem(HelpCategory.SIGN_IN, "How do I sign in?",
            "Use your email and password, or continue with Google."),
        HelpItem(HelpCategory.SIGN_IN, "I can't sign in",
            "Check your email and password. If you signed up with Google, use Google to sign in. If you still can't sign in, use Forgot password."),
        HelpItem(HelpCategory.VERIFICATION, "The code didn't arrive",
            "Check Spam and Promotions, wait a minute, then tap Resend code."),
        HelpItem(HelpCategory.VERIFICATION, "The code says it is invalid or expired",
            "Make sure you typed the newest code. If it has expired, tap Resend code to get a new one."),
        HelpItem(HelpCategory.RECOVERY, "I forgot my password",
            "On the sign-in screen, tap Forgot password and follow the steps. Recovery requests are limited to protect your account."),
        HelpItem(HelpCategory.DISCOVERY, "How does Discover choose people?",
            "Discover shows people based on your filters and settings, such as gender, age range, country and interests. You can hide yourself from Discover with Ghost Mode in Settings."),
        HelpItem(HelpCategory.MESSAGES, "Why is my message marked as a request?",
            "Until someone replies, a conversation with a person who is not your friend can stay a message request. Friends can always message each other."),
        HelpItem(HelpCategory.MESSAGES, "Is there a limit on messaging new people?",
            "New accounts can message up to 50 people who are not friends each day. Message a friend, or try again tomorrow."),
        HelpItem(HelpCategory.MESSAGES, "Who can message me?",
            "In Settings you can choose whether anyone or only approved connections can start message requests with you."),
        HelpItem(HelpCategory.ROOMS, "What are rooms?",
            "Rooms are shared group chat spaces for topics, events, and casual hangouts. Room owners and moderators can manage who is in them."),
        HelpItem(HelpCategory.CALLS, "Why can't I call someone?",
            "Calls are available after the other person accepts your message request, or when you are friends. Calls also need microphone permission, and video calls need camera permission."),
        HelpItem(HelpCategory.NOTIFICATIONS, "How do I change notification sounds or vibration?",
            "Open Settings and change the notification options you want."),
        HelpItem(HelpCategory.PRIVACY, "Who can see my profile and activity?",
            "In Settings you control profile visibility, online status and read receipts."),
        HelpItem(HelpCategory.SAFETY, "How do I report someone?",
            "Open their profile or message and use the report option. Reports are reviewed by the EchoTalks team."),
        HelpItem(HelpCategory.SAFETY, "How do I block someone?",
            "Open their profile and choose Block. Blocked people can't message or call you, and you won't see them in Discover.")
    )

    fun search(query: String, category: HelpCategory?): List<HelpItem> {
        val q = query.trim().lowercase()
        return items.filter { item ->
            (category == null || item.category == category) &&
                (q.isEmpty() || item.question.lowercase().contains(q) || item.answer.lowercase().contains(q))
        }
    }
}

@Composable
fun HelpCenterScreen() {
    var query by rememberSaveable { mutableStateOf("") }
    var categoryName by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = categoryName?.let { name -> HelpCategory.entries.firstOrNull { it.name == name } }
    val results = HelpCatalog.search(query, selected)

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("Search help") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("help_search_input")
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selected == null,
                        onClick = { categoryName = null },
                        label = { Text("All") }
                    )
                }
                items(HelpCategory.entries, key = { it.name }) { cat ->
                    FilterChip(
                        selected = selected == cat,
                        onClick = { categoryName = cat.name },
                        label = { Text(cat.label) }
                    )
                }
            }
        }
        if (results.isEmpty()) {
            item {
                Text(
                    text = "No help topics match your search. Try a shorter word.",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(results, key = { it.question }) { item ->
            HelpRow(item)
        }
    }
}

@Composable
private fun HelpRow(item: HelpItem) {
    var expanded by rememberSaveable(item.question) { mutableStateOf(false) }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .clickable { expanded = !expanded }
            .testTag("help_item_" + item.question.take(24).replace(" ", "_")),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.question,
                    modifier = Modifier.weight(1f),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Icon(
                    Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse answer" else "Expand answer",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (expanded) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = item.answer,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
