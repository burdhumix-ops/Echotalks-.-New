package co.znxdnd.echotalk.data.editor

/**
 * Pure Kotlin catalog of 14 named filters with intensity scaling and combined
 * brightness/contrast/saturation/warmth 4x5 color matrices.
 * Zero Android imports so JVM unit tests verify math directly.
 */
data class EditorFilterPreset(
    val id: String,
    val name: String,
    val brightness: Int = 0,  // -100..100
    val contrast: Int = 0,    // -100..100
    val saturation: Int = 0,  // -100..100
    val warmth: Int = 0       // -100..100
)

object FilterPresets {
    val ALL: List<EditorFilterPreset> = listOf(
        EditorFilterPreset(id = "original", name = "Original"),
        EditorFilterPreset(id = "vivid", name = "Vivid", contrast = 18, saturation = 28, brightness = 4),
        EditorFilterPreset(id = "warm_glow", name = "Warm Glow", warmth = 32, brightness = 6, saturation = 10),
        EditorFilterPreset(id = "cool_breeze", name = "Cool Breeze", warmth = -28, contrast = 10, brightness = 4),
        EditorFilterPreset(id = "golden_hour", name = "Golden Hour", warmth = 45, contrast = 12, saturation = 16, brightness = 5),
        EditorFilterPreset(id = "crisp", name = "Crisp", contrast = 28, saturation = 8, brightness = 4),
        EditorFilterPreset(id = "soft_pastel", name = "Soft Pastel", brightness = 16, contrast = -16, saturation = -12, warmth = 10),
        EditorFilterPreset(id = "film_fade", name = "Film Fade", brightness = 12, contrast = -20, saturation = -18, warmth = 14),
        EditorFilterPreset(id = "noir_mono", name = "Noir", saturation = -100, contrast = 35, brightness = -4),
        EditorFilterPreset(id = "classic_bw", name = "Classic B&W", saturation = -100, contrast = 14, brightness = 4),
        EditorFilterPreset(id = "vintage", name = "Vintage", warmth = 26, contrast = -10, saturation = -24, brightness = 2),
        EditorFilterPreset(id = "moody", name = "Moody", brightness = -14, contrast = 24, saturation = -22, warmth = -12),
        EditorFilterPreset(id = "bloom", name = "Bloom", brightness = 20, contrast = -12, saturation = 14, warmth = 12),
        EditorFilterPreset(id = "sunset_pop", name = "Sunset Pop", warmth = 38, contrast = 20, saturation = 34)
    )

    val AUTO_ENHANCE_ADJUSTMENTS = ColorAdjustmentsDoc(
        brightness = 8,
        contrast = 16,
        saturation = 12,
        warmth = 6
    )

    fun byId(id: String?): EditorFilterPreset =
        ALL.firstOrNull { it.id == id } ?: ALL.first()

    /**
     * Combines the chosen filter (scaled by [intensity] 0..100) with user [adjustments]
     * into effective [-100..100] values.
     */
    fun combineAdjustments(
        filterId: String,
        intensity: Int,
        adjustments: ColorAdjustmentsDoc
    ): ColorAdjustmentsDoc {
        val preset = byId(filterId)
        val t = EditRules.clampFilterIntensity(intensity) / 100f
        return ColorAdjustmentsDoc(
            brightness = EditRules.clampAdjustment((preset.brightness * t).toInt() + adjustments.brightness),
            contrast = EditRules.clampAdjustment((preset.contrast * t).toInt() + adjustments.contrast),
            saturation = EditRules.clampAdjustment((preset.saturation * t).toInt() + adjustments.saturation),
            warmth = EditRules.clampAdjustment((preset.warmth * t).toInt() + adjustments.warmth)
        )
    }

    /**
     * Returns a 20-float row-major ColorMatrix representing the combined adjustments.
     * Compatible with both Android `ColorMatrix(FloatArray)` and Compose `ColorFilter.colorMatrix`.
     */
    fun buildColorMatrix(
        filterId: String,
        intensity: Int,
        adjustments: ColorAdjustmentsDoc
    ): FloatArray {
        val eff = combineAdjustments(filterId, intensity, adjustments)
        val b = eff.brightness * 1.1f // offset -110..110
        val c = 1f + (eff.contrast / 100f) * 0.6f // 0.4..1.6
        val s = (1f + eff.saturation / 100f).coerceIn(0f, 2f) // 0.0..2.0
        val w = eff.warmth / 100f // -1.0..1.0

        val invSat = 1f - s
        val rLum = 0.2126f * invSat
        val gLum = 0.7152f * invSat
        val bLum = 0.0722f * invSat

        val contrastOffset = 128f * (1f - c) + b
        val rWarm = w * 22f
        val gWarm = w * 6f
        val bWarm = -w * 24f

        return floatArrayOf(
            c * (rLum + s), c * gLum,       c * bLum,       0f, contrastOffset + rWarm,
            c * rLum,       c * (gLum + s), c * bLum,       0f, contrastOffset + gWarm,
            c * rLum,       c * gLum,       c * (bLum + s), 0f, contrastOffset + bWarm,
            0f,             0f,             0f,             1f, 0f
        )
    }
}
