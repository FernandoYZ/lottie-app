package com.fernandoyz.lottie.presentation.onboarding.setup

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.semantics.heading
import com.fernandoyz.lottie.presentation.common.LottieCard
import com.fernandoyz.lottie.presentation.common.LottiePrimaryButton
import com.fernandoyz.lottie.presentation.common.LottieAlertDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.presentation.common.CalendarLegend
import com.fernandoyz.lottie.presentation.common.MonthCalendar
import com.fernandoyz.lottie.presentation.common.Tag
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import com.fernandoyz.lottie.presentation.history.messageRes
import com.fernandoyz.lottie.ui.theme.LottieTheme
import java.time.LocalDate
import java.time.YearMonth

const val SETUP_SAVE_BUTTON_TAG = "setup_save_button"

/** Stateful container: connects [SetupViewModel] with the stateless [SetupScreen]. */
@Composable
fun SetupRoute(
    viewModel: SetupViewModel,
    onSetupSaved: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleResumeEffect(viewModel) {
        viewModel.onResumed()
        onPauseOrDispose { }
    }

    LaunchedEffect(uiState.isSaved) {
        if (uiState.isSaved) onSetupSaved()
    }

    SetupScreen(
        uiState = uiState,
        onMonthChanged = viewModel::onMonthChanged,
        onDayTapped = viewModel::onDayTapped,
        onConfirm = viewModel::onConfirm,
        modifier = modifier,
    )
}

@Composable
fun SetupScreen(
    uiState: SetupUiState,
    onMonthChanged: (YearMonth) -> Unit,
    onDayTapped: (LocalDate) -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // setup-redesign: the page scrolls and the save button stays pinned at the bottom as a tall capsule.
    Column(modifier = modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        var showInfo by rememberSaveable { mutableStateOf(false) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.setup_title),
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            IconButton(onClick = { showInfo = true }) {
                Icon(painterResource(R.drawable.ic_solar_info_circle_linear), contentDescription = stringResource(R.string.setup_info_action))
            }
        }
        // short-setup: one line on screen; the details and the legend open from ⓘ.
        Text(text = stringResource(R.string.setup_instructions_short), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (showInfo) {
            LottieAlertDialog(
                onDismissRequest = { showInfo = false },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(stringResource(R.string.setup_instructions_details))
                        CalendarLegend(showEstimated = false)
                    }
                },
                confirmButton = { TextButton(onClick = { showInfo = false }) { Text(stringResource(R.string.action_close)) } },
            )
        }

        LottieCard(modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.padding(12.dp)) {
                MonthCalendar(
                    initialMonth = uiState.month,
                    marksFor = uiState::marksFor,
                    today = uiState.today,
                    onMonthChanged = onMonthChanged,
                    onDayClick = onDayTapped,
                )
            }
        }

        val count = uiState.menstruations.size
        if (count > 0) {
            Tag(pluralStringResource(R.plurals.setup_marked_count, count, count))
        }

        val error = uiState.rejection?.let { stringResource(it.messageRes()) }
            ?: if (uiState.saveFailed) stringResource(R.string.setup_save_error) else null
        if (error != null) {
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

    }
        LottiePrimaryButton(onClick = onConfirm, enabled = uiState.canConfirm, modifier = Modifier.padding(24.dp).testTag(SETUP_SAVE_BUTTON_TAG)) {
            if (uiState.isSaving) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Text(stringResource(R.string.setup_save))
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SetupScreenPreview() {
    LottieTheme {
        SetupScreen(
            uiState = SetupUiState(
                today = LocalDate.of(2026, 11, 19),
                menstruations = listOf(MenstruationRecord(1, LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 6))),
            ),
            onMonthChanged = {},
            onDayTapped = {},
            onConfirm = {},
        )
    }
}
