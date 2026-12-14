package com.fernandoyz.lottie.presentation.history

import com.fernandoyz.lottie.presentation.common.LottieAlertDialog
import com.fernandoyz.lottie.presentation.common.LocalNavBarSpace
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.VerticalDivider
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.fernandoyz.lottie.domain.PeriodEstimate
import java.time.format.TextStyle
import java.util.Locale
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

        else -> {
            // history-redesign: completed cycles newest first, the current one on its own card.
            val cycles = uiState.cycles.sortedByDescending { it.start }
            val current = cycles.firstOrNull { it.isCurrent }
            val past = cycles.filter { !it.isCurrent }
            val included = past.filter { it.start !in uiState.excludedStarts }.mapNotNull { it.lengthDays }
            LazyColumn(
                modifier = modifier.fillMaxSize().testTag("history_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp + LocalNavBarSpace.current),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text(
                        stringResource(R.string.history_section),
                        style = MaterialTheme.typography.headlineLarge,
                        modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() },
                    )
                }
                item { Summary(uiState.averageCycleLengthDays, uiState.averagePeriodLengthDays, spreadDays(included), uiState.allCyclesExcluded, uiState.cyclesTooLong) }
                if (past.size >= 2) item { CyclesChart(past.take(CHART_CYCLES).reversed(), uiState.averageCycleLengthDays, uiState.excludedStarts) }
                current?.let { cycle ->
                    item(key = cycle.start.toEpochDay()) {
                        CurrentCycleCard(cycle, uiState.estimate, uiState.today, excluded = cycle.start in uiState.excludedStarts) { onOpenCycle(cycle.start) }
                    }
                }
                val longest = maxOf(past.maxOfOrNull { it.lengthDays ?: 1 } ?: 1, uiState.averageCycleLengthDays ?: 1)
                past.groupBy { it.start.year }.forEach { (year, yearCycles) ->
                    item(key = "year_$year") {
                        Text(
                            year.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, top = 8.dp).semantics { heading() },
                        )
                    }
                    item(key = "cycles_$year") {
                        LottieCard(modifier = Modifier.fillMaxWidth()) {
                            Column {
                                yearCycles.forEachIndexed { index, cycle ->
                                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
                                    CycleRow(
                                        cycle = cycle,
                                        today = uiState.today,
                                        longestDays = longest,
                                        excluded = cycle.start in uiState.excludedStarts,
                                        onClick = { onOpenCycle(cycle.start) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val CHART_CYCLES = 12

/** The typical distance from the mean cycle, in whole days; null with fewer than two cycles. */
private fun spreadDays(lengths: List<Int>): Int? {
    if (lengths.size < 2) return null
    val mean = lengths.average()
    return kotlin.math.round(kotlin.math.sqrt(lengths.sumOf { (it - mean) * (it - mean) } / lengths.size)).toInt()
}

/** history-redesign: the three figures on one card, split by hairlines; without data, a dash and the reason behind ⓘ. */
@Composable
private fun Summary(averageCycle: Int?, averagePeriod: Int?, spread: Int?, allExcluded: Boolean, tooLong: Boolean) {
    LottieCard(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            StatTile(
                value = averageCycle?.toString(),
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
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
            StatTile(
                value = averagePeriod?.toString(),
                label = stringResource(R.string.history_tile_period),
                sentence = averagePeriod?.let { pluralStringResource(R.plurals.stats_average_period, it, it) }
                    ?: stringResource(if (allExcluded) R.string.stats_average_period_all_excluded else R.string.stats_average_period_missing),
                infoLabel = stringResource(R.string.history_tile_period_info),
                tag = "history_tile_period",
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
            StatTile(
                value = spread?.let { "±$it" },
                label = stringResource(R.string.history_tile_spread),
                sentence = spread?.let { pluralStringResource(R.plurals.history_spread_sentence, it, it) } ?: stringResource(R.string.history_spread_missing),
                infoLabel = stringResource(R.string.history_tile_spread_info),
                tag = "history_tile_spread",
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun StatTile(value: String?, label: String, sentence: String, infoLabel: String, tag: String, modifier: Modifier) {
    var showInfo by rememberSaveable { mutableStateOf(false) }
    Row(modifier = modifier.padding(start = 12.dp, top = 14.dp, bottom = 14.dp, end = 4.dp), verticalAlignment = Alignment.Top) {
        // Screen readers hear the whole sentence ("Duración media del ciclo: 28 días").
        // The sentence replaces the texts below: merging them next to a description makes Compose split the tile
        // into two nodes, and the tag would land on the one without the sentence.
        Column(modifier = Modifier.weight(1f).clearAndSetSemantics { contentDescription = sentence; testTag = tag }) {
            Text(text = value ?: "—", style = MaterialTheme.typography.headlineMedium)
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (value == null) {
            IconButton(onClick = { showInfo = true }, modifier = Modifier.size(32.dp).testTag("${tag}_info")) {
                Icon(painterResource(R.drawable.ic_solar_info_circle_linear), contentDescription = infoLabel, modifier = Modifier.size(18.dp))
            }
        }
    }
    if (showInfo) {
        LottieAlertDialog(
            onDismissRequest = { showInfo = false },
            text = { Text(sentence, modifier = Modifier.testTag("${tag}_info_text")) },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text(stringResource(R.string.action_close)) } },
            modifier = Modifier.exposeTestTags(),
        )
    }
}

/**
 * history-redesign: the last completed cycles as bars, oldest on the left, each with its menstruation at the
 * bottom, over a dashed line at the mean. Tapping a bar names its dates and length above the chart.
 */
@Composable
private fun CyclesChart(cycles: List<CycleSummary>, meanDays: Int?, excludedStarts: Set<LocalDate>) {
    val colors = MaterialTheme.colorScheme
    var selected by rememberSaveable(cycles.size) { mutableStateOf<Int?>(null) }
    val maxDays = maxOf(CHART_MAX_DAYS, cycles.maxOf { it.lengthDays ?: 0 })
    fun fraction(days: Int) = ((days.coerceIn(CHART_MIN_DAYS, maxDays) - CHART_MIN_DAYS).toFloat() / (maxDays - CHART_MIN_DAYS)).coerceAtLeast(0.06f)
    val selectedCycle = selected?.let(cycles::getOrNull)
    LottieCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 16.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(pluralStringResource(R.plurals.history_chart_title, cycles.size, cycles.size), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                selectedCycle?.let { cycle ->
                    Text(
                        stringResource(R.string.history_chart_selected, formatShortDate(cycle.start), cycle.lengthDays ?: 0),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
            Box(modifier = Modifier.fillMaxWidth().height(CHART_HEIGHT)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.fillMaxSize().padding(bottom = CHART_LABEL_HEIGHT).selectableGroup(),
                ) {
                    cycles.forEachIndexed { index, cycle ->
                        val length = cycle.lengthDays ?: 0
                        val on = selected == index
                        val faded = (selected != null && !on) || cycle.start in excludedStarts
                        val spoken = pluralStringResource(R.plurals.stats_past_cycle, length, formatShortDate(cycle.start), formatShortDate(cycle.end ?: cycle.start), length)
                        Column(
                            verticalArrangement = Arrangement.Bottom,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(fraction(length))
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (faded) colors.primaryContainer.copy(alpha = 0.6f) else colors.primaryContainer)
                                .selectable(selected = on, role = Role.Tab, onClick = { selected = if (on) null else index })
                                .semantics { contentDescription = spoken },
                        ) {
                            val periodShare = ((cycle.menstruationDays ?: 0).toFloat() / length.coerceAtLeast(1)).coerceIn(0f, 1f)
                            if (periodShare > 0f) {
                                Box(Modifier.fillMaxWidth().fillMaxHeight(periodShare).background(if (faded) colors.primary.copy(alpha = 0.4f) else colors.primary))
                            }
                        }
                    }
                }
                meanDays?.let { mean ->
                    // The mean as a dashed line across the bars, with its value on the left.
                    val meanFraction = fraction(mean)
                    BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(bottom = CHART_LABEL_HEIGHT).clearAndSetSemantics {}) {
                        val y = maxHeight * (1f - meanFraction)
                        val outline = colors.outline
                        Canvas(modifier = Modifier.fillMaxWidth().height(2.dp).offset(y = y - 1.dp)) {
                            drawLine(outline, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), strokeWidth = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f)))
                        }
                        Text(
                            stringResource(R.string.history_chart_mean, mean),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier
                                .offset(y = y - 18.dp)
                                .background(colors.surfaceContainerLowest, RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp),
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter).clearAndSetSemantics {}) {
                    cycles.forEachIndexed { index, cycle ->
                        Text(
                            cycle.start.month.getDisplayName(TextStyle.NARROW, Locale.forLanguageTag("es")).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected == index) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

private const val CHART_MIN_DAYS = 20
private const val CHART_MAX_DAYS = 40
private val CHART_HEIGHT = 150.dp
private val CHART_LABEL_HEIGHT = 18.dp

/** history-redesign: the cycle in progress, how far it is and when the next menstruation is expected. */
@Composable
private fun CurrentCycleCard(cycle: CycleSummary, estimate: PeriodEstimate?, today: LocalDate, excluded: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val day = cycle.dayOfCycle ?: 1
    val expectedLength = estimate?.start?.let { java.time.temporal.ChronoUnit.DAYS.between(cycle.start, it).toInt() }?.takeIf { it > 0 } ?: day
    val total = maxOf(expectedLength, day)
    val periodDays = (cycle.menstruationDays ?: day).coerceAtMost(day)
    LottieCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = stringResource(R.string.summary_open), onClick = onClick)
                .semantics(mergeDescendants = true) {
                    testTag = "history_cycle_${cycle.start}"
                }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val description = cycleDescription(cycle, excluded)
            Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.clearAndSetSemantics { contentDescription = description }) {
                Text(stringResource(R.string.history_current_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(stringResource(R.string.history_since, formatCompactDate(cycle.start, today)), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(colors.surfaceContainerHighest).clearAndSetSemantics {},
            ) {
                Box(Modifier.weight(periodDays.toFloat().coerceAtLeast(0.01f)).fillMaxHeight().background(colors.primary))
                if (day > periodDays) Box(Modifier.weight((day - periodDays).toFloat()).fillMaxHeight().background(colors.primaryContainer))
                if (total > day) Box(Modifier.weight((total - day).toFloat()).fillMaxHeight())
            }
            Text(
                estimate?.let { stringResource(R.string.history_current_next, day, formatCompactDate(it.start, today)) } ?: stringResource(R.string.stats_current_day, day),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    }
}

/** What screen readers hear for a cycle: its dates, its day, its menstruation and whether it is excluded. */
@Composable
private fun cycleDescription(cycle: CycleSummary, excluded: Boolean): String {
    val start = formatShortDate(cycle.start)
    return listOfNotNull(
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
}

/**
 * One completed cycle: dates and length, a thin bar as long as the cycle with its menstruation inside,
 * and the menstruation days (STATISTICS §3). Screen readers hear the full sentences.
 */
@Composable
private fun CycleRow(cycle: CycleSummary, today: LocalDate, longestDays: Int, excluded: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val compactStart = formatCompactDate(cycle.start, today)
    val dates = cycle.end?.let { stringResource(R.string.history_range, compactStart, formatCompactDate(it, today)) } ?: stringResource(R.string.history_since, compactStart)
    val length = cycle.lengthDays ?: 1
    val description = cycleDescription(cycle, excluded)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = stringResource(R.string.summary_open), onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                testTag = "history_cycle_${cycle.start}"
            }
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .alpha(if (excluded) 0.5f else 1f),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = dates, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (excluded) Tag(stringResource(R.string.history_excluded_short))
            Text(text = pluralStringResource(R.plurals.history_days, length, length), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth(length.toFloat() / longestDays.coerceAtLeast(length))
                .height(6.dp)
                .clip(CircleShape)
                .background(colors.surfaceContainerHighest)
                .clearAndSetSemantics {},
        ) {
            val period = (cycle.menstruationDays ?: 0).coerceIn(0, length)
            if (period > 0) Box(Modifier.weight(period.toFloat()).fillMaxHeight().background(colors.primary))
            if (length > period) Box(Modifier.weight((length - period).toFloat()).fillMaxHeight())
        }
        cycle.menstruationDays?.let {
            Text(pluralStringResource(R.plurals.history_row_period, it, it), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        }
    }
}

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
