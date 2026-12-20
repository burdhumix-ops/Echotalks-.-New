package co.znxdnd.echotalk.data.editor

/**
 * Pure Kotlin immutable 100-step undo/redo history for [EditDocument].
 * Never mutates the original source media.
 */
data class EditHistory(
    val current: EditDocument,
    val undoStack: List<EditDocument> = emptyList(),
    val redoStack: List<EditDocument> = emptyList()
) {
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val undoCount: Int get() = undoStack.size
    val redoCount: Int get() = redoStack.size

    fun push(next: EditDocument): EditHistory {
        if (next == current) return this
        val nextUndo = (undoStack + current).takeLast(MAX_STEPS)
        return EditHistory(
            current = next,
            undoStack = nextUndo,
            redoStack = emptyList()
        )
    }

    /** Updates current document for live drag/slider preview without adding an undo step. */
    fun preview(next: EditDocument): EditHistory {
        if (next == current) return this
        return copy(current = next)
    }

    /** Commits a live preview using the baseline snapshot captured before the gesture started. */
    fun commitFrom(baseline: EditDocument): EditHistory {
        if (baseline == current) return this
        val nextUndo = (undoStack + baseline).takeLast(MAX_STEPS)
        return EditHistory(
            current = current,
            undoStack = nextUndo,
            redoStack = emptyList()
        )
    }

    fun undo(): EditHistory {
        if (undoStack.isEmpty()) return this
        val previous = undoStack.last()
        val nextUndo = undoStack.dropLast(1)
        val nextRedo = (redoStack + current).takeLast(MAX_STEPS)
        return EditHistory(
            current = previous,
            undoStack = nextUndo,
            redoStack = nextRedo
        )
    }

    fun redo(): EditHistory {
        if (redoStack.isEmpty()) return this
        val next = redoStack.last()
        val nextRedo = redoStack.dropLast(1)
        val nextUndo = (undoStack + current).takeLast(MAX_STEPS)
        return EditHistory(
            current = next,
            undoStack = nextUndo,
            redoStack = nextRedo
        )
    }

    fun resetTo(initial: EditDocument): EditHistory = push(initial)

    companion object {
        const val MAX_STEPS = 100
    }
}
