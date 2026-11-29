package com.fernandoyz.lottie.presentation.common

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.HistoryChange

/**
 * "Menstruación registrada · Deshacer" after a history change (undo-snackbars S1). It stays a few seconds;
 * closing it keeps the change.
 */
@Composable
fun UndoSnackbar(change: HistoryChange?, onUndo: () -> Unit, onDismissed: () -> Unit, modifier: Modifier = Modifier) {
    val host = remember { SnackbarHostState() }
    val message = change?.let {
        stringResource(
            when (it) {
                is HistoryChange.Added -> R.string.undo_added
                is HistoryChange.Changed -> R.string.undo_changed
                is HistoryChange.Deleted -> R.string.undo_deleted
            },
        )
    }
    val action = stringResource(R.string.undo_action)
    val currentOnUndo by rememberUpdatedState(onUndo)
    val currentOnDismissed by rememberUpdatedState(onDismissed)

    // A newer change cancels this effect, which closes the shown snackbar before the new one.
    LaunchedEffect(change) {
        if (message == null) return@LaunchedEffect
        when (host.showSnackbar(message, actionLabel = action, withDismissAction = true, duration = SnackbarDuration.Long)) {
            SnackbarResult.ActionPerformed -> currentOnUndo()
            SnackbarResult.Dismissed -> currentOnDismissed()
        }
    }
    // Leaving the screen closes it for good: coming back must not offer an old change again.
    DisposableEffect(Unit) { onDispose { currentOnDismissed() } }
    SnackbarHost(host, modifier)
}
