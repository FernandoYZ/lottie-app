package com.fernandoyz.lottie.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.HistoryChange

const val UNDO_BUTTON_TAG = "undo_button"

/**
 * "Menstruación registrada · Deshacer" after a history change (undo-snackbars S1). It stays a few seconds;
 * closing it keeps the change. Drawn as a Lottie card: a white rounded card with a check, a soft
 * "Deshacer" pill and a thin rose line that shrinks while the undo is still possible.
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
    SnackbarHost(host, modifier) { data -> UndoCard(data) }
}

@Composable
private fun UndoCard(data: SnackbarData) {
    // The same timeout SnackbarHost applies (longer with accessibility services), so the line ends with it.
    val accessibility = LocalAccessibilityManager.current
    val timeoutMs = remember(accessibility) {
        accessibility?.calculateRecommendedTimeoutMillis(LONG_DURATION_MS, containsIcons = true, containsText = true, containsControls = true)
            ?: LONG_DURATION_MS
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shadowElevation = 8.dp,
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(32.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_solar_check_circle_linear),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = data.visuals.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                data.visuals.actionLabel?.let { label ->
                    FilledTonalButton(onClick = data::performAction, modifier = Modifier.testTag(UNDO_BUTTON_TAG)) { Text(label) }
                }
                IconButton(onClick = data::dismiss) {
                    Icon(
                        painterResource(R.drawable.ic_solar_close_circle_linear),
                        contentDescription = stringResource(R.string.action_close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            // Time left to undo: a thin rose line that shrinks from the start.
            Box(
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 6.dp)
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
            ) {
                // A platform View animator, not a Compose animation: a 10 s Compose animation would keep
                // the screen "busy", so UI tests would fast-forward the clock past the snackbar's timeout.
                val lineColor = MaterialTheme.colorScheme.primary.toArgb()
                AndroidView(
                    factory = { context ->
                        View(context).apply {
                            setBackgroundColor(lineColor)
                            pivotX = 0f
                        }
                    },
                    update = { view ->
                        if (view.tag != data) {
                            view.tag = data
                            view.animate().cancel()
                            view.scaleX = 1f
                            view.animate().scaleX(0f).setDuration(timeoutMs).setInterpolator(LinearInterpolator()).start()
                        }
                    },
                    onRelease = { view -> view.animate().cancel() },
                    modifier = Modifier.fillMaxWidth().height(3.dp),
                )
            }
        }
    }
}

/** SnackbarDuration.Long before the accessibility adjustment. */
private const val LONG_DURATION_MS = 10_000L
