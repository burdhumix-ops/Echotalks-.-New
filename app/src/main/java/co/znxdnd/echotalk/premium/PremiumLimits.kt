package co.znxdnd.echotalk.premium

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import co.znxdnd.echotalk.ui.components.design.EPrimaryButton

enum class LimitKey {
    PINNED_CHATS,
    FOLDERS,
    CUSTOM_THEMES,
    QUICK_REPLIES,
    SCHEDULED_MESSAGES,
    REACTIONS,
    STICKER_SETS
}

fun Entitlements.limit(key: LimitKey): Int = when (key) {
    LimitKey.PINNED_CHATS -> limits.pinnedChats
    LimitKey.FOLDERS -> limits.folders
    LimitKey.CUSTOM_THEMES -> limits.customThemes
    LimitKey.QUICK_REPLIES -> limits.quickReplies
    LimitKey.SCHEDULED_MESSAGES -> limits.scheduledMessages
    LimitKey.REACTIONS -> limits.reactions
    LimitKey.STICKER_SETS -> limits.stickerSets
}

fun Entitlements.premiumTargetLimit(key: LimitKey): Int = when (key) {
    LimitKey.PINNED_CHATS -> Entitlements.PREMIUM_DEFAULT_LIMITS.pinnedChats
    LimitKey.FOLDERS -> Entitlements.PREMIUM_DEFAULT_LIMITS.folders
    LimitKey.CUSTOM_THEMES -> Entitlements.PREMIUM_DEFAULT_LIMITS.customThemes
    LimitKey.QUICK_REPLIES -> Entitlements.PREMIUM_DEFAULT_LIMITS.quickReplies
    LimitKey.SCHEDULED_MESSAGES -> Entitlements.PREMIUM_DEFAULT_LIMITS.scheduledMessages
    LimitKey.REACTIONS -> Entitlements.PREMIUM_DEFAULT_LIMITS.reactions
    LimitKey.STICKER_SETS -> Entitlements.PREMIUM_DEFAULT_LIMITS.stickerSets
}

fun limitReachedMessage(currentLimit: Int, premiumLimit: Int): String =
    "You've reached the limit of $currentLimit. Premium raises it to $premiumLimit."

@Composable
fun LimitReachedDialog(
    currentLimit: Int,
    premiumLimit: Int,
    onSeePremium: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Limit reached") },
        text = { Text(limitReachedMessage(currentLimit, premiumLimit)) },
        confirmButton = {
            EPrimaryButton(
                text = "See Premium",
                onClick = onSeePremium,
                modifier = Modifier.testTag("limit_see_premium_button")
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("limit_not_now_button")
            ) {
                Text("Not now")
            }
        }
    )
}
