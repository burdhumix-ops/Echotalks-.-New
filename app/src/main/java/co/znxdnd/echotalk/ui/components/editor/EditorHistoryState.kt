package co.znxdnd.echotalk.ui.components.editor

import android.os.Bundle
import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import co.znxdnd.echotalk.image.AspectPreset
import co.znxdnd.echotalk.image.ColorAdjustments
import co.znxdnd.echotalk.image.CropTransformState
import co.znxdnd.echotalk.image.EditorBrushStyle
import co.znxdnd.echotalk.image.EditorStroke
import co.znxdnd.echotalk.image.EditorTextOverlay
import co.znxdnd.echotalk.image.FilterPreset
import co.znxdnd.echotalk.image.TextOverlayStyle
import kotlin.math.abs

enum class StudioEditorTab(val label: String) {
    FILTERS("Filters"),
    ADJUST("Adjust"),
    CROP("Crop"),
    DRAW("Draw"),
    TEXT("Text")
}

enum class AdjustParam(
    val label: String,
    val min: Float,
    val max: Float,
    val default: Float
) {
    EXPOSURE("Exposure", -0.8f, 0.8f, 0f),
    BRIGHTNESS("Brightness", -0.8f, 0.8f, 0f),
    CONTRAST("Contrast", 0.6f, 1.6f, 1f),
    SATURATION("Saturation", 0f, 1.9f, 1f),
    WARMTH("Warmth", -0.8f, 0.8f, 0f),
    TINT("Tint", -0.8f, 0.8f, 0f),
    CLARITY("Clarity", 0f, 1f, 0f),
    FADE("Fade", 0f, 1f, 0f),
    VIGNETTE("Vignette", 0f, 1f, 0f);

    fun read(adj: ColorAdjustments): Float = when (this) {
        EXPOSURE -> adj.exposure
        BRIGHTNESS -> adj.brightness
        CONTRAST -> adj.contrast
        SATURATION -> adj.saturation
        WARMTH -> adj.warmth
        TINT -> adj.tint
        CLARITY -> adj.clarity
        FADE -> adj.fade
        VIGNETTE -> adj.vignette
    }

    fun write(adj: ColorAdjustments, value: Float): ColorAdjustments {
        val clamped = value.coerceIn(min, max)
        return when (this) {
            EXPOSURE -> adj.copy(exposure = clamped)
            BRIGHTNESS -> adj.copy(brightness = clamped)
            CONTRAST -> adj.copy(contrast = clamped)
            SATURATION -> adj.copy(saturation = clamped)
            WARMTH -> adj.copy(warmth = clamped)
            TINT -> adj.copy(tint = clamped)
            CLARITY -> adj.copy(clarity = clamped)
            FADE -> adj.copy(fade = clamped)
            VIGNETTE -> adj.copy(vignette = clamped)
        }
    }

    fun isModified(adj: ColorAdjustments): Boolean = abs(read(adj) - default) > 0.01f
}

data class EditorSnapshot(
    val adjustments: ColorAdjustments = ColorAdjustments(),
    val transform: CropTransformState = CropTransformState(),
    val strokes: List<EditorStroke> = emptyList(),
    val textOverlays: List<EditorTextOverlay> = emptyList()
) {
    val hasEdits: Boolean
        get() = !adjustments.isIdentity ||
            transform.hasCrop ||
            transform.rotationDegrees != 0 ||
            transform.flipHorizontal ||
            transform.flipVertical ||
            transform.aspectPreset != AspectPreset.FREE ||
            strokes.isNotEmpty() ||
            textOverlays.isNotEmpty()
}

data class EditorHistoryState(
    val current: EditorSnapshot = EditorSnapshot(),
    val undoStack: List<EditorSnapshot> = emptyList(),
    val redoStack: List<EditorSnapshot> = emptyList()
) {
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val hasUnsavedEdits: Boolean get() = current.hasEdits

    fun commit(next: EditorSnapshot): EditorHistoryState {
        if (next == current) return this
        val nextUndo = (undoStack + current).takeLast(MAX_HISTORY_STEPS)
        return EditorHistoryState(
            current = next,
            undoStack = nextUndo,
            redoStack = emptyList()
        )
    }

    fun preview(next: EditorSnapshot): EditorHistoryState {
        if (next == current) return this
        return copy(current = next)
    }

    fun commitFrom(baseline: EditorSnapshot): EditorHistoryState {
        if (baseline == current) return this
        val nextUndo = (undoStack + baseline).takeLast(MAX_HISTORY_STEPS)
        return EditorHistoryState(
            current = current,
            undoStack = nextUndo,
            redoStack = emptyList()
        )
    }

    fun undo(): EditorHistoryState {
        if (undoStack.isEmpty()) return this
        val prev = undoStack.last()
        val nextUndo = undoStack.dropLast(1)
        val nextRedo = (redoStack + current).takeLast(MAX_HISTORY_STEPS)
        return EditorHistoryState(
            current = prev,
            undoStack = nextUndo,
            redoStack = nextRedo
        )
    }

    fun redo(): EditorHistoryState {
        if (redoStack.isEmpty()) return this
        val next = redoStack.last()
        val nextRedo = redoStack.dropLast(1)
        val nextUndo = (undoStack + current).takeLast(MAX_HISTORY_STEPS)
        return EditorHistoryState(
            current = next,
            undoStack = nextUndo,
            redoStack = nextRedo
        )
    }

    fun resetParam(param: AdjustParam): EditorHistoryState {
        val nextAdj = param.write(current.adjustments, param.default)
        return commit(current.copy(adjustments = nextAdj))
    }

    fun resetAll(): EditorHistoryState = commit(EditorSnapshot())

    companion object {
        const val MAX_HISTORY_STEPS = 50

        fun snapAdjustValue(param: AdjustParam, rawValue: Float): Float {
            val clamped = rawValue.coerceIn(param.min, param.max)
            val snapHalfWidth = (param.max - param.min) * 0.03f
            return if (abs(clamped - param.default) <= snapHalfWidth) param.default else clamped
        }

        fun interpolateAutoEnhance(
            basePreset: FilterPreset,
            baseIntensity: Float,
            target: ColorAdjustments,
            strength: Float
        ): ColorAdjustments {
            val t = strength.coerceIn(0f, 1f)
            return ColorAdjustments(
                exposure = target.exposure * t,
                brightness = target.brightness * t,
                contrast = 1f + (target.contrast - 1f) * t,
                saturation = 1f + (target.saturation - 1f) * t,
                warmth = target.warmth * t,
                tint = target.tint * t,
                clarity = target.clarity * t,
                fade = target.fade * t,
                vignette = target.vignette * t,
                filterPreset = basePreset,
                filterIntensity = baseIntensity
            )
        }
    }
}

val EditorHistoryStateSaver: Saver<EditorHistoryState, Bundle> = Saver(
    save = { state ->
        Bundle().apply {
            putBundle("current", snapshotToBundle(state.current))
            putInt("undo_count", state.undoStack.size)
            state.undoStack.forEachIndexed { idx, snap ->
                putBundle("undo_$idx", snapshotToBundle(snap))
            }
            putInt("redo_count", state.redoStack.size)
            state.redoStack.forEachIndexed { idx, snap ->
                putBundle("redo_$idx", snapshotToBundle(snap))
            }
        }
    },
    restore = { bundle ->
        val current = bundle.getBundle("current")?.let(::bundleToSnapshot) ?: EditorSnapshot()
        val undoCount = bundle.getInt("undo_count", 0)
        val undo = (0 until undoCount).mapNotNull { i ->
            bundle.getBundle("undo_$i")?.let(::bundleToSnapshot)
        }
        val redoCount = bundle.getInt("redo_count", 0)
        val redo = (0 until redoCount).mapNotNull { i ->
            bundle.getBundle("redo_$i")?.let(::bundleToSnapshot)
        }
        EditorHistoryState(current = current, undoStack = undo, redoStack = redo)
    }
)

private fun snapshotToBundle(snap: EditorSnapshot): Bundle = Bundle().apply {
    val a = snap.adjustments
    putFloat("adj_exp", a.exposure)
    putFloat("adj_bri", a.brightness)
    putFloat("adj_con", a.contrast)
    putFloat("adj_sat", a.saturation)
    putFloat("adj_war", a.warmth)
    putFloat("adj_tin", a.tint)
    putFloat("adj_cla", a.clarity)
    putFloat("adj_fad", a.fade)
    putFloat("adj_vig", a.vignette)
    putString("adj_pre", a.filterPreset.name)
    putFloat("adj_int", a.filterIntensity)

    val t = snap.transform
    putFloat("tr_l", t.left)
    putFloat("tr_t", t.top)
    putFloat("tr_r", t.right)
    putFloat("tr_b", t.bottom)
    putInt("tr_rot", t.rotationDegrees)
    putBoolean("tr_fh", t.flipHorizontal)
    putBoolean("tr_fv", t.flipVertical)
    putString("tr_asp", t.aspectPreset.name)

    putInt("stroke_count", snap.strokes.size)
    snap.strokes.forEachIndexed { idx, s ->
        putFloatArray("st_x_$idx", s.normalizedPoints.map { it.x }.toFloatArray())
        putFloatArray("st_y_$idx", s.normalizedPoints.map { it.y }.toFloatArray())
        putInt("st_col_$idx", s.color.toArgb())
        putFloat("st_w_$idx", s.strokeWidthFraction)
        putString("st_sty_$idx", s.style.name)
        putFloat("st_a_$idx", s.alpha)
    }

    putInt("text_count", snap.textOverlays.size)
    snap.textOverlays.forEachIndexed { idx, o ->
        putString("tx_id_$idx", o.id)
        putString("tx_txt_$idx", o.text)
        putFloat("tx_x_$idx", o.xFraction)
        putFloat("tx_y_$idx", o.yFraction)
        putFloat("tx_s_$idx", o.scale)
        putInt("tx_col_$idx", o.color.toArgb())
        putString("tx_sty_$idx", o.style.name)
    }
}

private fun bundleToSnapshot(b: Bundle): EditorSnapshot {
    val preset = runCatching { FilterPreset.valueOf(b.getString("adj_pre") ?: FilterPreset.ORIGINAL.name) }
        .getOrDefault(FilterPreset.ORIGINAL)
    val adjustments = ColorAdjustments(
        exposure = b.getFloat("adj_exp", 0f),
        brightness = b.getFloat("adj_bri", 0f),
        contrast = b.getFloat("adj_con", 1f),
        saturation = b.getFloat("adj_sat", 1f),
        warmth = b.getFloat("adj_war", 0f),
        tint = b.getFloat("adj_tin", 0f),
        clarity = b.getFloat("adj_cla", 0f),
        fade = b.getFloat("adj_fad", 0f),
        vignette = b.getFloat("adj_vig", 0f),
        filterPreset = preset,
        filterIntensity = b.getFloat("adj_int", 1f)
    )
    val aspect = runCatching { AspectPreset.valueOf(b.getString("tr_asp") ?: AspectPreset.FREE.name) }
        .getOrDefault(AspectPreset.FREE)
    val transform = CropTransformState(
        left = b.getFloat("tr_l", 0f),
        top = b.getFloat("tr_t", 0f),
        right = b.getFloat("tr_r", 1f),
        bottom = b.getFloat("tr_b", 1f),
        rotationDegrees = b.getInt("tr_rot", 0),
        flipHorizontal = b.getBoolean("tr_fh", false),
        flipVertical = b.getBoolean("tr_fv", false),
        aspectPreset = aspect
    )
    val strokeCount = b.getInt("stroke_count", 0)
    val strokes = (0 until strokeCount).map { idx ->
        val xs = b.getFloatArray("st_x_$idx") ?: FloatArray(0)
        val ys = b.getFloatArray("st_y_$idx") ?: FloatArray(0)
        val pts = (0 until minOf(xs.size, ys.size)).map { i -> Offset(xs[i], ys[i]) }
        val style = runCatching { EditorBrushStyle.valueOf(b.getString("st_sty_$idx") ?: EditorBrushStyle.PEN.name) }
            .getOrDefault(EditorBrushStyle.PEN)
        EditorStroke(
            normalizedPoints = pts,
            color = Color(b.getInt("st_col_$idx", Color.White.toArgb())),
            strokeWidthFraction = b.getFloat("st_w_$idx", 0.02f),
            style = style,
            alpha = b.getFloat("st_a_$idx", 1f)
        )
    }
    val textCount = b.getInt("text_count", 0)
    val textOverlays = (0 until textCount).map { idx ->
        val style = runCatching { TextOverlayStyle.valueOf(b.getString("tx_sty_$idx") ?: TextOverlayStyle.PILL.name) }
            .getOrDefault(TextOverlayStyle.PILL)
        EditorTextOverlay(
            id = b.getString("tx_id_$idx") ?: "tx_$idx",
            text = b.getString("tx_txt_$idx") ?: "",
            xFraction = b.getFloat("tx_x_$idx", 0.5f),
            yFraction = b.getFloat("tx_y_$idx", 0.5f),
            scale = b.getFloat("tx_s_$idx", 1f),
            color = Color(b.getInt("tx_col_$idx", Color.White.toArgb())),
            style = style
        )
    }
    return EditorSnapshot(
        adjustments = adjustments,
        transform = transform,
        strokes = strokes,
        textOverlays = textOverlays
    )
}
