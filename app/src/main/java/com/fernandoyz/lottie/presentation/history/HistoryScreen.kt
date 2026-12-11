package com.fernandoyz.lottie.presentation.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import com.fernandoyz.lottie.presentation.common.LottieCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import com.fernandoyz.lottie.presentation.common.exposeTestTags
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.CycleSummary
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import com.fernandoyz.lottie.presentation.common.Tag
import com.fernandoyz.lottie.presentation.common.formatCompactDate
import com.fernandoyz.lottie.presentation.common.formatShortDate
import com.fernandoyz.lottie.ui.theme.LottieTheme
import java.time.LocalDate

/** Stateful container: connects [HistoryViewModel] with the stateless [HistoryScreen]. */
@Composable
fun HistoryRoute(
    viewModel: HistoryViewModel,
    onOpenCycle: (LocalDate) -> Unit,
    onEditMenstruations: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    HistoryScreen(
        uiState = uiState,
        onRetry = viewModel::retry,
        onOpenCycle = onOpenCycle,
        onEditMenstruations = onEditMenstruations,
        modifier = modifier,
    )
}

/** History tab: cycle averages and one row per cycle, newest first (STATISTICS §2-§3). */
@Composable
fun HistoryScreen(
    uiState: HistoryUiState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenCycle: (LocalDate) -> Unit = {},
    onEditMenstruations: () -> Unit = {},
) {
    when {
        uiState.isLoading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }

        uiState.loadFailed -> Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.history_load_error))
            Button(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
        }

        // history-empty-action: nothing to list yet, so point straight to where menstruations are marked.
        uiState.records.isEmpty() -> Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.history_empty), modifier = Modifier.testTag("history_empty"))
            Button(onClick = onEditMenstruations, modifier = Modifier.testTag("history_empty_action")) {
                Text(stringResource(R.string.history_empty_action))
            }
        }

        else -> LazyColumn(
            modifier = modifier.fillMaxSize().testTag("history_list"),
            contentPadding = PaddingValues(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // tab-titles: no "Historial" title, the bottom bar already says it.
            item { Summary(uiState.averageCycleLengthDays, uiState.averagePeriodLengthDays, uiState.allCyclesExcluded, uiState.cyclesTooLong) }
            val longest = maxOf(
                uiState.cycles.maxOf { it.lengthDays ?: it.dayOfCycle ?: 1 },
                uiState.averageCycleLengthDays ?: 1,
            )
            items(uiState.cycles, key = { it.start.toEpochDay() }) { cycle ->
                CycleRow(
                    cycle = cycle,
                    today = uiState.today,
                    longestDays = longest,
                    meanDays = uiState.averageCycleLengthDays,
                    excluded = cycle.start in uiState.excludedStarts,
                    onClick = { onOpenCycle(cycle.start) },
                )
                HorizontalDivider()
            }
        }
    }
}

/** history-tiles: the two means as big numbers; without data, a dash and the reason behind ⓘ. */
@Composable
private fun Summary(averageCycle: Int?, averagePeriod: Int?, allExcluded: Boolean, tooLong: Boolean) {
    // Both tiles as tall as the taller one, also when a label wraps.
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        StatTile(
            value = averageCycle,
            label = stringResource(R.string.history_tile_cycle),
            sentence = averageCycle?.let { pluralStringResource(R.plurals.stats_average_cycle, it, it) }
                ?: stringResource(
                    when {
                        allExcluded -> R.string.stats_average_cycle_all_excluded
                        tooLong -> R.string.stats_average_cycle_too_long
                        else -> R.string.stats_average_cycle_missing
                    },
                ),
            infoLabel = stringResource(R.string.history_tile_cycle_info),
            tag = "history_tile_cycle",
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        StatTile(
            value = averagePeriod,
            label = stringResource(R.string.history_tile_period),
            sentence = averagePeriod?.let { pluralStringResource(R.plurals.stats_average_period, it, it) }
                ?: stringResource(if (allExcluded) R.string.stats_average_period_all_excluded else R.string.stats_average_period_missing),
            infoLabel = stringResource(R.string.history_tile_period_info),
            tag = "history_tile_period",
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
    }
}

@Composable
private fun StatTile(value: Int?, label: String, sentence: String, infoLabel: String, tag: String, modifier: Modifier) {
    var showInfo by rememberSaveable { mutableStateOf(false) }
    LottieCard(modifier = modifier) {
        Row(modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.Top) {
            // Screen readers hear the whole sentence ("Duración media del ciclo: 28 días").
            // The sentence replaces the texts below: merging them next to a description makes Compose split the tile
            // into two nodes, and the tag would land on the one without the sentence.
            Column(modifier = Modifier.weight(1f).clearAndSetSemantics { contentDescription = sentence; testTag = tag }) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(text = value?.toString() ?: "—", style = MaterialTheme.typography.displaySmall)
                    if (value != null) {
                        Text(
                            text = pluralStringResource(R.plurals.history_days_unit, value),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                }
                Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (value == null) {
                IconButton(onClick = { showInfo = true }, modifier = Modifier.testTag("${tag}_info")) {
                    Icon(painterResource(R.drawable.ic_solar_info_circle_linear), contentDescription = infoLabel)
                }
            }
        }
    }
    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            text = { Text(sentence, modifier = Modifier.testTag("${tag}_info_text")) },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text(stringResource(R.string.action_close)) } },
            modifier = Modifier.exposeTestTags(),
        )
    }
}

/**
 * One cycle in one line, dates and length, over a bar with the menstruation days inside (STATISTICS §3, history-tiles).
 * Screen readers hear the full sentences.
 */
@Composable
private fun CycleRow(cycle: CycleSummary, today: LocalDate, longestDays: Int, meanDays: Int?, excluded: Boolean, onClick: () -> Unit) {
    val start = formatShortDate(cycle.start)
    val compactStart = formatCompactDate(cycle.start, today)
    val dates = when {
        cycle.end != null -> stringResource(R.string.history_range, compactStart, formatCompactDate(cycle.end, today))
        else -> stringResource(R.string.history_since, compactStart)
    }
    val length = when {
        cycle.lengthDays != null -> pluralStringResource(R.plurals.history_days, cycle.lengthDays, cycle.lengthDays)
        cycle.dayOfCycle != null -> stringResource(R.string.stats_current_day, cycle.dayOfCycle)
        else -> null
    }
    val description = listOfNotNull(
        when {
            !cycle.isCurrent -> pluralStringResource(
                R.plurals.stats_past_cycle, cycle.lengthDays!!, start, formatShortDate(cycle.end!!), cycle.lengthDays,
            )
            cycle.end != null -> stringResource(R.string.stats_current_range, start, formatShortDate(cycle.end))
            else -> stringResource(R.string.stats_current_since, start)
        },
        cycle.dayOfCycle?.let { stringResource(R.string.stats_current_day, it) },
        cycle.menstruationDays?.let { pluralStringResource(R.plurals.stats_menstruation, it, it) }
            ?: stringResource(R.string.stats_menstruation_ongoing),
        // Excluding deletes nothing: the cycle stays listed (PREDICTIONS §5.2).
        if (excluded) stringResource(R.string.stats_excluded) else null,
    ).joinToString(". ")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = stringResource(R.string.summary_open), onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                testTag = "history_cycle_${cycle.start}"
            }
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = dates, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            if (excluded) Tag(stringResource(R.string.history_excluded_short))
            length?.let { Text(text = it, style = MaterialTheme.typography.titleMedium) }
        }
        CycleBar(
            cycleDays = cycle.lengthDays ?: cycle.dayOfCycle ?: 1,
            // While the menstruation is in progress, only the days already lived are coloured.
            menstruationDays = cycle.menstruationDays ?: cycle.dayOfCycle ?: 0,
            showCount = cycle.menstruationDays != null,
            longestDays = longestDays,
            meanDays = meanDays,
            dimmed = excluded,
        )
    }
}

/** Decorative: the row description already says the same for screen readers. */
@Composable
private fun CycleBar(cycleDays: Int, menstruationDays: Int, showCount: Boolean, longestDays: Int, meanDays: Int?, dimmed: Boolean) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth().height(22.dp).alpha(if (dimmed) 0.4f else 1f).clearAndSetSemantics {},
    ) {
        val dayWidth = maxWidth / longestDays
        val menstruationWidth = dayWidth * menstruationDays.coerceAtMost(cycleDays)
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(dayWidth * cycleDays)
                .height(18.dp)
                .background(colors.surfaceVariant, CircleShape),
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(menstruationWidth)
                .height(18.dp)
                .background(colors.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            // The menstruation days inside their own segment, when it is wide enough to read.
            if (showCount && menstruationWidth >= MIN_COUNT_WIDTH) {
                Text(
                    text = menstruationDays.toString(),
                    // Centred in the bar and never clipped, also with a large font.
                    style = MaterialTheme.typography.labelSmall.copy(lineHeight = MaterialTheme.typography.labelSmall.fontSize),
                    color = colors.onPrimary,
                    modifier = Modifier.wrapContentHeight(unbounded = true),
                )
            }
        }
        if (meanDays != null) {
            Box(
                modifier = Modifier
                    .offset(x = dayWidth * meanDays - 1.dp)
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(colors.onSurface),
            )
        }
    }
}

private val MIN_COUNT_WIDTH = 20.dp

@Preview(showBackground = true)
@Composable
private fun HistoryScreenPreview() {
    LottieTheme {
        HistoryScreen(
            uiState = HistoryUiState(
                today = LocalDate.of(2026, 6, 15),
                isLoading = false,
                records = listOf(
                    MenstruationRecord(2, LocalDate.of(2026, 6, 12), LocalDate.of(2026, 6, 17)),
                    MenstruationRecord(1, LocalDate.of(2026, 5, 14), LocalDate.of(2026, 5, 17)),
                ),
            ),
            onRetry = {},
        )
    }
}
