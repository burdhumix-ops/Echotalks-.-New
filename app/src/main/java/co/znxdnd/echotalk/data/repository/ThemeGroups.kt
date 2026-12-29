package co.znxdnd.echotalk.data.repository

/** Credit shown for the two artwork themes. */
const val SPECIAL_ARTWORK_CREDIT = "Artwork by Suseth Macías"

/** The three sections of the theme picker, in display order. */
enum class ThemeGroup(val title: String, val subtitle: String) {
    THEME("Themes", "Calm, static backgrounds"),
    LIVE("Live Themes", "Slow animated backgrounds"),
    SPECIAL("Special Themes", "$SPECIAL_ARTWORK_CREDIT. Tilt the phone to move it.")
}

/** The picker section a theme belongs to. Every AppTheme belongs to exactly one section. */
fun AppTheme.themeGroup(): ThemeGroup = when (this) {
    AppTheme.AURORA_PULSE,
    AppTheme.MINT_GLOW_LIVE,
    AppTheme.EMBER_SMOKE,
    AppTheme.OCEAN_HAZE,
    AppTheme.VIOLET_DUSK,
    AppTheme.FOREST_MIST,
    AppTheme.ROSE_CLOUD -> ThemeGroup.LIVE
    AppTheme.SPECIAL_AIKO, AppTheme.SPECIAL_WEB -> ThemeGroup.SPECIAL
    else -> ThemeGroup.THEME
}

/** Themes hidden from the picker. Their ids stay in the code, so saved choices keep working. */
val HIDDEN_FROM_PICKER: Set<AppTheme> = setOf(AppTheme.MIDNIGHT_SLATE, AppTheme.CLASSIC)

fun AppTheme.isVisibleInPicker(): Boolean = this !in HIDDEN_FROM_PICKER

/** The visible theme that a hidden theme turns into. Visible themes map to themselves. */
fun AppTheme.pickerReplacement(): AppTheme = when (this) {
    AppTheme.MIDNIGHT_SLATE -> AppTheme.IOS_GLASS
    AppTheme.CLASSIC -> AppTheme.AURORA_BLOOM
    else -> this
}

/** Credit line for the artwork themes. Null for every other theme. */
fun AppTheme.themeCredit(): String? = when (this) {
    AppTheme.SPECIAL_AIKO, AppTheme.SPECIAL_WEB -> SPECIAL_ARTWORK_CREDIT
    else -> null
}
