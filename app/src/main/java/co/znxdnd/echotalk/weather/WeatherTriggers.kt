package co.znxdnd.echotalk.weather

enum class WeatherKind(val emoji: String, val displayName: String, val description: String) {
    SNOW("\u2744\uFE0F", "Snow", "Soft flakes fall and sway."),
    AUTUMN("\uD83C\uDF41", "Autumn", "Leaves spin and drift."),
    RAIN("\uD83C\uDF27\uFE0F", "Rain", "Thin drops fall, with small ripples."),
    SPRING("\uD83C\uDF3C", "Spring", "Petals drift and turn."),
    SUMMER("\uD83C\uDF1E", "Summer", "A warm glow and slow dust.")
}

object WeatherTriggers {
    private val triggers: Map<String, WeatherKind> = mapOf(
        "\u2744" to WeatherKind.SNOW,
        "\uD83C\uDF41" to WeatherKind.AUTUMN,
        "\uD83C\uDF27" to WeatherKind.RAIN,
        "\uD83C\uDF3C" to WeatherKind.SPRING,
        "\uD83C\uDF1E" to WeatherKind.SUMMER
    )

    fun primaryKind(text: String): WeatherKind? {
        val cleaned = text.replace("\uFE0F", "")
        return triggers.entries
            .mapNotNull { (emoji, kind) ->
                cleaned.indexOf(emoji).takeIf { it >= 0 }?.let { it to kind }
            }
            .minByOrNull { it.first }
            ?.second
    }
}
