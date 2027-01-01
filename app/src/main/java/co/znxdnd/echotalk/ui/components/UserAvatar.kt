package co.znxdnd.echotalk.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import java.text.BreakIterator
import java.util.Locale
import kotlin.math.abs

/**
 * Curated high-contrast gradient palette for deterministic per-user avatars.
 * Tuned so white monogram initials remain legible and visually distinct across light and dark themes.
 */
data class AvatarGradientStyle(
    val id: String,
    val startColor: Color,
    val midColor: Color,
    val endColor: Color,
    val glowColor: Color,
    val highlightOffsetX: Float,
    val highlightOffsetY: Float
)

object AvatarIdentityGenerator {

    private data class RawPalette(
        val id: String,
        val startArgb: Long,
        val midArgb: Long,
        val endArgb: Long,
        val glowArgb: Long
    )

    // 12 harmonious luminous palettes with rich depth and crisp white text contrast.
    private val palettes = listOf(
        RawPalette("coral_sunset", 0xFFFF7A59, 0xFFF24C6B, 0xFFC92A5A, 0xFFFFC1A6),
        RawPalette("ocean_drift", 0xFF39A0FF, 0xFF1D6EF2, 0xFF1545B8, 0xFF9ED4FF),
        RawPalette("emerald_mint", 0xFF34D399, 0xFF10A87E, 0xFF0A6F5E, 0xFF9CF3D1),
        RawPalette("royal_violet", 0xFFA770FF, 0xFF7C4DFF, 0xFF5328B8, 0xFFD9C2FF),
        RawPalette("amber_glow", 0xFFFFB547, 0xFFF58220, 0xFFC94F12, 0xFFFFE0A3),
        RawPalette("berry_plum", 0xFFE86BB8, 0xFFC23B8E, 0xFF812066, 0xFFFFBCE5),
        RawPalette("arctic_teal", 0xFF2ED3E6, 0xFF119BB8, 0xFF0C617D, 0xFF9CF1FA),
        RawPalette("indigo_night", 0xFF7A8CFF, 0xFF4F5FE8, 0xFF2F34A3, 0xFFC4CDFF),
        RawPalette("rose_ember", 0xFFFF6B8A, 0xFFDE3B5F, 0xFF9E1B42, 0xFFFFB9C9),
        RawPalette("jade_lagoon", 0xFF4AD9B3, 0xFF18A999, 0xFF0D6B68, 0xFFAEF5E2),
        RawPalette("tangerine_pop", 0xFFFF965A, 0xFFED5D3B, 0xFFB82F22, 0xFFFFD0B3),
        RawPalette("sky_periwinkle", 0xFF60B8FF, 0xFF4E7DF2, 0xFF3B48BA, 0xFFB8DDFF)
    )

    /**
     * Stable FNV-1a 32-bit hash so every user gets the exact same visual identity
     * across devices, launches, and accounts.
     */
    fun stableHash(seed: String): Int {
        val normalized = seed.trim().lowercase(Locale.US)
        if (normalized.isEmpty()) return 0
        var hash = -0x7ee3623b // 0x811c9dc5
        for (i in normalized.indices) {
            hash = hash xor normalized[i].code
            hash *= 0x01000193
        }
        return hash and 0x7FFFFFFF
    }

    fun paletteIndexFor(userId: String, displayName: String): Int {
        val seed = userId.trim().ifBlank { displayName.trim() }
        if (seed.isEmpty()) return 1 // calm ocean drift fallback for unnamed empty states
        return abs(stableHash(seed)) % palettes.size
    }

    fun styleFor(userId: String, displayName: String): AvatarGradientStyle {
        val seed = userId.trim().ifBlank { displayName.trim() }
        val hash = stableHash(seed)
        val raw = palettes[if (seed.isEmpty()) 1 else (abs(hash) % palettes.size)]
        // Slightly vary the light orb position deterministically so even same-palette users feel unique.
        val orbX = 0.18f + ((hash shr 4) and 0x0F) / 15f * 0.42f
        val orbY = 0.12f + ((hash shr 8) and 0x0F) / 15f * 0.34f
        return AvatarGradientStyle(
            id = raw.id,
            startColor = Color(raw.startArgb),
            midColor = Color(raw.midArgb),
            endColor = Color(raw.endArgb),
            glowColor = Color(raw.glowArgb),
            highlightOffsetX = orbX,
            highlightOffsetY = orbY
        )
    }

    /**
     * Extracts up to 2 crisp grapheme-safe uppercase initials from [displayName].
     * Examples: "Maya Lin" -> "ML", "@alex_rivera" -> "AR", "Zavier" -> "Z", "" -> "".
     */
    fun extractInitials(displayName: String): String {
        val cleaned = displayName
            .trim()
            .removePrefix("@")
            .replace(Regex("[_.,:/\\-]+"), " ")
            .trim()
        if (cleaned.isEmpty()) return ""

        val words = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return ""

        val firstLetter = firstReadableGrapheme(words.first()) ?: return ""
        if (words.size == 1) {
            return firstLetter.uppercase(Locale.getDefault())
        }
        val lastLetter = firstReadableGrapheme(words.last()) ?: ""
        return (firstLetter + lastLetter).uppercase(Locale.getDefault())
    }

    private fun firstReadableGrapheme(token: String): String? {
        val iterator = BreakIterator.getCharacterInstance(Locale.getDefault())
        iterator.setText(token)
        var start = iterator.first()
        var end = iterator.next()
        while (end != BreakIterator.DONE) {
            val grapheme = token.substring(start, end)
            val firstCp = grapheme.codePointAt(0)
            if (Character.isLetterOrDigit(firstCp)) {
                return grapheme
            }
            start = end
            end = iterator.next()
        }
        return null
    }
}

/**
 * Luminous deterministic initials avatar rendered when a user hasn't uploaded a profile photo
 * or while their photo is loading / unavailable.
 */
@Composable
fun GradientInitialsAvatar(
    displayName: String,
    userId: String = "",
    size: Dp = 48.dp,
    fontSize: TextUnit? = null,
    modifier: Modifier = Modifier,
    borderWidth: Dp = 0.dp,
    borderColor: Color = Color.Transparent
) {
    val style = remember(userId, displayName) {
        AvatarIdentityGenerator.styleFor(userId = userId, displayName = displayName)
    }
    val initials = remember(displayName) {
        AvatarIdentityGenerator.extractInitials(displayName)
    }
    val resolvedFontSize = fontSize ?: when {
        size <= 28.dp -> 10.sp
        size <= 36.dp -> 13.sp
        size <= 44.dp -> 15.sp
        size <= 56.dp -> 18.sp
        size <= 76.dp -> 24.sp
        size <= 112.dp -> 34.sp
        size <= 150.dp -> 44.sp
        else -> 64.sp
    }

    val shapeModifier = modifier
        .size(size)
        .clip(CircleShape)
        .then(
            if (borderWidth > 0.dp && borderColor.alpha > 0f) {
                Modifier.border(borderWidth, borderColor, CircleShape)
            } else {
                Modifier
            }
        )

    Box(
        modifier = shapeModifier.testTag("gradient_initials_avatar"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Diagonal base gradient
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(style.startColor, style.midColor, style.endColor),
                    start = Offset(0f, 0f),
                    end = Offset(this.size.width, this.size.height)
                )
            )
            // Soft luminous highlight orb (varies slightly per user)
            val orbCenter = Offset(
                x = this.size.width * style.highlightOffsetX,
                y = this.size.height * style.highlightOffsetY
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        style.glowColor.copy(alpha = 0.42f),
                        Color.Transparent
                    ),
                    center = orbCenter,
                    radius = this.size.minDimension * 0.72f
                ),
                radius = this.size.minDimension * 0.72f,
                center = orbCenter
            )
            // Subtle bottom-right depth crescent for tactile polish
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    center = Offset(this.size.width * 0.88f, this.size.height * 0.92f),
                    radius = this.size.minDimension * 0.65f
                ),
                radius = this.size.minDimension * 0.65f,
                center = Offset(this.size.width * 0.88f, this.size.height * 0.92f)
            )
        }

        if (initials.isNotEmpty()) {
            Text(
                text = initials,
                color = Color.White,
                fontSize = resolvedFontSize,
                fontWeight = FontWeight.Bold,
                letterSpacing = if (initials.length == 2) 0.5.sp else 0.sp,
                maxLines = 1
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size((size.value * 0.5f).dp)
            )
        }
    }
}

/**
 * Primary reusable avatar across the entire app.
 * Renders the user's uploaded photo when present and reachable, and seamlessly displays their
 * unique [GradientInitialsAvatar] when unset, loading, or failing to load.
 */
@Composable
fun UserAvatar(
    displayName: String,
    avatarUrl: String,
    userId: String = "",
    size: Dp = 48.dp,
    fontSize: TextUnit? = null,
    contentDescription: String? = null,
    borderWidth: Dp = 0.dp,
    borderColor: Color = Color.Transparent,
    modifier: Modifier = Modifier
) {
    val cleanUrl = avatarUrl.trim()
    val description = contentDescription ?: displayName.ifBlank { "Member" }
    val ringModifier = modifier
        .size(size)
        .clip(CircleShape)
        .then(
            if (borderWidth > 0.dp && borderColor.alpha > 0f) {
                Modifier.border(borderWidth, borderColor, CircleShape)
            } else {
                Modifier
            }
        )

    if (cleanUrl.isNotBlank()) {
        SubcomposeAsyncImage(
            model = rememberBoundedImageRequest(
                data = cleanUrl,
                width = size
            ),
            contentDescription = description,
            contentScale = ContentScale.Crop,
            modifier = ringModifier,
            loading = {
                GradientInitialsAvatar(
                    displayName = displayName,
                    userId = userId,
                    size = size,
                    fontSize = fontSize
                )
            },
            error = {
                GradientInitialsAvatar(
                    displayName = displayName,
                    userId = userId,
                    size = size,
                    fontSize = fontSize
                )
            }
        )
    } else {
        GradientInitialsAvatar(
            displayName = displayName,
            userId = userId,
            size = size,
            fontSize = fontSize,
            modifier = ringModifier
        )
    }
}
