package com.fernandoyz.lottie.presentation.common

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.HistoryChange

const val UNDO_BUTTON_TAG = "undo_button"

/**
 * "Menstruación registrada · Deshacer" after a history change (undo-snackbars S1). It stays a few seconds;
 * closing it keeps the change. A single dark line with one action, so it stands apart from the content;
 * swipe it sideways to close it early.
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
        when (host.showSnackbar(message, actionLabel = action, duration = SnackbarDuration.Long)) {
            SnackbarResult.ActionPerformed -> currentOnUndo()
            SnackbarResult.Dismissed -> currentOnDismissed()
        }
    }
    // Leaving the screen closes it for good: coming back must not offer an old change again.
    DisposableEffect(Unit) { onDispose { currentOnDismissed() } }
    SnackbarHost(host, modifier) { data -> UndoBar(data) }
}

@Composable
private fun UndoBar(data: SnackbarData) {
    val swipe = rememberSwipeToDismissBoxState()
    LaunchedEffect(swipe.currentValue) {
        if (swipe.currentValue != SwipeToDismissBoxValue.Settled) data.dismiss()
    }
    SwipeToDismissBox(
        state = swipe,
        backgroundContent = {},
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            shadowElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.heightIn(min = 52.dp).padding(start = 16.dp, end = 4.dp),
            ) {
                Text(
                    text = data.visuals.message,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                data.visuals.actionLabel?.let { label ->
                    TextButton(onClick = data::performAction, modifier = Modifier.testTag(UNDO_BUTTON_TAG)) {
                        Text(label, color = MaterialTheme.colorScheme.inversePrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
