package co.znxdnd.echotalk.ui.components

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import kotlinx.coroutines.withTimeoutOrNull

const val UNDO_SNACKBAR_DURATION_MS = 5_000L

suspend fun showUndo(
    hostState: SnackbarHostState,
    message: String,
    actionLabel: String = "Undo",
    durationMs: Long = UNDO_SNACKBAR_DURATION_MS,
    onUndo: () -> Unit
) {
    hostState.currentSnackbarData?.dismiss()
    val result = withTimeoutOrNull(durationMs) {
        hostState.showSnackbar(
            message = message,
            actionLabel = actionLabel,
            duration = SnackbarDuration.Indefinite
        )
    }
    if (result == null) {
        hostState.currentSnackbarData?.dismiss()
    } else if (result == SnackbarResult.ActionPerformed) {
        onUndo()
    }
}

suspend fun showUndoWithCommit(
    hostState: SnackbarHostState,
    message: String,
    actionLabel: String = "Undo",
    durationMs: Long = UNDO_SNACKBAR_DURATION_MS,
    onRestore: () -> Unit,
    onCommit: suspend () -> Unit,
    onError: ((String) -> Unit)? = null
) {
    hostState.currentSnackbarData?.dismiss()
    val result = withTimeoutOrNull(durationMs) {
        hostState.showSnackbar(
            message = message,
            actionLabel = actionLabel,
            duration = SnackbarDuration.Indefinite
        )
    }
    if (result == SnackbarResult.ActionPerformed) {
        onRestore()
    } else {
        try {
            onCommit()
        } catch (t: Throwable) {
            onRestore()
            onError?.invoke(t.localizedMessage ?: "Operation failed")
        }
    }
}
