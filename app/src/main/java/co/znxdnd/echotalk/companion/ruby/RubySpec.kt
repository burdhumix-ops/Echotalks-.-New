package co.znxdnd.echotalk.companion.ruby

/**
 * Exact reference specification for Ruby, the 3D EchoTalk companion.
 * All proportions and colours derive from the reference sheet (W=490, H=450).
 * Ruby is a companion character aged 24 in story, labelled "Companion" everywhere.
 */
object RubySpec {
    const val NAME: String = "Ruby"
    const val LABEL: String = "Companion"
    const val AGE_YEARS: Int = 24
    const val PREFS_KEY: String = "companion_ruby"
    const val GLB_ASSET_PATH: String = "Ruby_Companion.glb"
    const val CUTOUT_DRAWABLE_NAME: String = "ruby_companion_cutout"

    const val REF_WIDTH: Int = 490
    const val REF_HEIGHT: Int = 450

    // Base model licensing metadata (NEEDS_OUTSIDE_CODE for download/import).
    const val BASE_MODEL_PREFERRED: String =
        "Stylized Chibi Girl - Rigged 3D Character (Game-Ready) by DanilGOE (Superhive, Commercial License)"
    const val BASE_MODEL_FALLBACK: String =
        "Anime Girl - Rigged Low-Poly (CGTrader, Royalty-Free License)"

    // Mesh budgets & checks
    const val MIN_TRIANGLES: Int = 40_000
    const val MAX_TRIANGLES: Int = 70_000
    const val MIN_FRONT_CURLS: Int = 40
    const val MIN_BACK_CURLS: Int = 60
    const val FRONT_CURL_TURNS: Int = 3
    const val FRONT_CURL_RADIUS_HEAD_RATIO: Float = 0.025f
    const val OUTLINE_THICKNESS_H_RATIO: Float = 0.006f
    const val EAR_CONE_SIDES: Int = 8
    const val EAR_CLEARANCE_DEG: Float = 15f
    const val POSE_ROTATION_DEG: Float = 0f

    // Silhouette & vertical bounds (normalized to H=450 / W=490)
    const val HAIR_TOP_Y: Float = 0.013f
    const val BACK_HAIR_BOTTOM_Y: Float = 0.984f
    const val FEET_BOTTOM_Y: Float = 0.984f
    const val HEAD_WIDTH_W_RATIO: Float = 0.56f
    const val BODY_WIDTH_W_RATIO: Float = 0.34f
    const val TOTAL_HEIGHT_H_RATIO: Float = 0.971f

    // Eye centres & size (normalized to W=490, H=450)
    const val LEFT_EYE_X: Float = 0.280f
    const val RIGHT_EYE_X: Float = 0.504f
    const val EYE_Y: Float = 0.424f
    const val EYE_WIDTH_W_RATIO: Float = 0.092f
    const val EYE_RADIUS_W_RATIO: Float = 0.046f
    const val EYE_HIGHLIGHT_COUNT: Int = 2

    // Facial feature positions (normalized to W=490, H=450)
    const val NOSE_X: Float = 0.371f
    const val NOSE_Y: Float = 0.493f
    const val MOUTH_X: Float = 0.371f
    const val MOUTH_Y: Float = 0.524f
    const val LEFT_BLUSH_X: Float = 0.235f
    const val RIGHT_BLUSH_X: Float = 0.561f
    const val BLUSH_Y: Float = 0.511f
    const val BLUSH_ALPHA: Float = 0.55f

    // Ear tip anchors (normalized to W=490, H=450)
    const val LEFT_EAR_TIP_X: Float = 0.045f
    const val RIGHT_EAR_TIP_X: Float = 0.974f
    const val EAR_TIP_Y: Float = 0.280f

    // Exact Section 1 Hex Palette
    object Palette {
        // Hair
        const val HAIR_PRIMARY = 0xFFC23C3AL
        const val HAIR_SHADOW = 0xFF78222BL
        const val HAIR_DEEP_SHADOW = 0xFF4D1517L
        const val HAIR_HIGHLIGHT_TINT = 0xFFE68179L

        // Ears (brown pointed ears with base + tip sections)
        const val EAR_BASE = 0xFF966941L
        const val EAR_TIP = 0xFF956746L

        // Skin, face, blush & mouth
        const val SKIN_BASE = 0xFFF3E0DAL
        const val NOSE_DOT = 0xFFF5E2DCL
        const val MOUTH_TONGUE = 0xFFE68179L
        const val BLUSH = 0xFFE68179L

        // Eyes
        const val EYE_IRIS_LIGHT = 0xFF828182L
        const val EYE_IRIS_DARK = 0xFF545251L
        const val EYE_PUPIL = 0xFF080404L
        const val EYE_SCLERA = 0xFFF5F3F2L
        const val EYE_HIGHLIGHT = 0xFFFFFFFFL

        // Outfit (adult sleeveless top w/ 3 bands, black bottoms & shoes — not a school uniform)
        const val TOP_BASE = 0xFF262728L
        const val TOP_BAND = 0xFF545251L
        const val TOP_BAND_COUNT = 3
        const val BOTTOMS = 0xFF010202L
        const val SHOES = 0xFF080404L

        // Outline
        const val OUTLINE = 0xFF080404L
    }

    // Required toon ramp levels
    val TOON_RAMP_LEVELS: List<Float> = listOf(1.0f, 0.78f, 0.55f)

    // Required Blender bones for animated ears
    val EAR_BONES: List<String> = listOf(
        "EarLeft_Base",
        "EarLeft_Tip",
        "EarRight_Base",
        "EarRight_Tip"
    )

    // Required facial shape keys
    val SHAPE_KEYS: List<String> = listOf(
        "Blink",
        "SmileOpen",
        "BrowRaise",
        "BrowFrown"
    )

    // Required ear bone actions
    val EAR_ACTIONS: List<String> = listOf(
        "EarTwitch",
        "EarPerk",
        "EarDroop",
        "EarFlutter"
    )

    // Required body bone actions
    val BODY_ACTIONS: List<String> = listOf(
        "Idle",
        "Wave",
        "Hop",
        "Dance",
        "Stretch",
        "Read"
    )

    // Verification thresholds (Section 7)
    const val MIN_SILHOUETTE_IOU: Float = 0.92f
    const val MAX_COLOR_DELTA_E2000: Float = 4.0f
    const val MAX_KEY_POSITION_ERROR_RATIO: Float = 0.015f

    // Exact copy constants
    const val UNKNOWN_REPLY: String = "I'm not sure about that. Tell me more?"
    const val DAILY_HELLO_TEXT: String = "Ruby says hello. Tap to say hi."

    // Safe bounds for companion UI
    const val CHAT_HEADER_DP: Int = 160
    const val VISIT_WIDGET_DP: Int = 72
    const val FRIENDS_ROW_MIN_DP: Int = 48

    // FPS targets
    const val FPS_CHAT: Int = 60
    const val FPS_FRIENDS_LIST: Int = 30
    const val FPS_BATTERY_SAVER: Int = 15

    fun allPaletteColors(): Map<String, Long> = mapOf(
        "hair_primary" to Palette.HAIR_PRIMARY,
        "hair_shadow" to Palette.HAIR_SHADOW,
        "hair_deep_shadow" to Palette.HAIR_DEEP_SHADOW,
        "hair_highlight_tint" to Palette.HAIR_HIGHLIGHT_TINT,
        "ear_base" to Palette.EAR_BASE,
        "ear_tip" to Palette.EAR_TIP,
        "skin_base" to Palette.SKIN_BASE,
        "nose_dot" to Palette.NOSE_DOT,
        "mouth_tongue" to Palette.MOUTH_TONGUE,
        "blush" to Palette.BLUSH,
        "eye_iris_light" to Palette.EYE_IRIS_LIGHT,
        "eye_iris_dark" to Palette.EYE_IRIS_DARK,
        "eye_pupil" to Palette.EYE_PUPIL,
        "eye_sclera" to Palette.EYE_SCLERA,
        "eye_highlight" to Palette.EYE_HIGHLIGHT,
        "top_base" to Palette.TOP_BASE,
        "top_band" to Palette.TOP_BAND,
        "bottoms" to Palette.BOTTOMS,
        "shoes" to Palette.SHOES,
        "outline" to Palette.OUTLINE
    )

    fun isAdultNonUniformOutfit(): Boolean =
        Palette.TOP_BAND_COUNT == 3 &&
            Palette.TOP_BASE == 0xFF262728L &&
            Palette.TOP_BAND == 0xFF545251L &&
            Palette.BOTTOMS == 0xFF010202L &&
            Palette.SHOES == 0xFF080404L
}
