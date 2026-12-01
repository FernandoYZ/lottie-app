package com.fernandoyz.lottie.presentation.history

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandoyz.lottie.R
import androidx.compose.foundation.clickable
import com.fernandoyz.lottie.domain.JournalEntry
import androidx.compose.ui.text.style.TextOverflow
import androidx.annotation.StringRes
import com.fernandoyz.lottie.domain.BodySummary
import androidx.compose.ui.geometry.Size
import com.fernandoyz.lottie.domain.LogCategory
import com.fernandoyz.lottie.presentation.common.LocalHideSexualContent
import com.fernandoyz.lottie.domain.CyclePhase
import com.fernandoyz.lottie.domain.CycleSummary
import com.fernandoyz.lottie.domain.CycleSummaryStats
import com.fernandoyz.lottie.domain.DayLevels
import com.fernandoyz.lottie.domain.RangeSummary
import com.fernandoyz.lottie.domain.SummaryRange
import com.fernandoyz.lottie.presentation.calendar.nameRes
import com.fernandoyz.lottie.presentation.common.formatCompactDate
import com.fernandoyz.lottie.presentation.common.formatShortDate
import com.fernandoyz.lottie.presentation.dailylog.optionLabelRes
import java.time.LocalDate

/** Stateful container: the summary of the cycle that starts on [initialStart] (CYCLE_SUMMARY §2). */
@Composable
fun CycleSummaryRoute(
    viewModel: HistoryViewModel,
    initialStart: LocalDate,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenDailyLog: (LocalDate) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var start by rememberSaveable { mutableLongStateOf(initialStart.toEpochDay()) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    CycleSummaryScreen(
        uiState = uiState,
        start = LocalDate.ofEpochDay(start),
        range = SummaryRange.entries[tab],
        onCycleChanged = { start = it.toEpochDay() },
        onRangeChanged = { tab = it.ordinal },
        onExcludedChanged = { excluded -> viewModel.onCycleExcludedChanged(LocalDate.ofEpochDay(start), excluded) },
        onOpenDailyLog = onOpenDailyLog,
        onBack = onBack,
        modifier = modifier,
    )
}

@Composable
fun CycleSummaryScreen(
    uiState: HistoryUiState,
    start: LocalDate,
    range: SummaryRange,
    onCycleChanged: (LocalDate) -> Unit,
    onRangeChanged: (SummaryRange) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onExcludedChanged: (Boolean) -> Unit = {},
    onOpenDailyLog: (LocalDate) -> Unit = {},
) {
    Column(modifier = modifier.fillMaxSize()) {
        IconButton(onClick = onBack, modifier = Modifier.padding(8.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.daily_log_back))
        }
        if (uiState.isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return
        }
        // Newest first, as in History.
        val cycles = uiState.cycles
        val index = cycles.indexOfFirst { it.start == start }
        val cycle = cycles.getOrNull(index)
        if (cycle == null) {
            Text(stringResource(R.string.history_empty), modifier = Modifier.padding(24.dp))
            return
        }
        val hidden = if (LocalHideSexualContent.current) setOf(LogCategory.Sex) else emptySet()
        // Remembered: recomposing (a tab change, a scroll) must not walk every day of the cycle again (smooth-ui S4).
        val summary = remember(cycle, range, uiState.records, uiState.estimate, uiState.logs, uiState.today, hidden) {
            CycleSummaryStats.summarize(cycle, range, uiState.records, uiState.estimate, uiState.logs, uiState.today, hidden)
        }
        // "Registraste N de M días" is for the whole cycle, next to its dates (CYCLE_SUMMARY §2).
        val whole = remember(cycle, uiState.records, uiState.estimate, uiState.logs, uiState.today) {
            CycleSummaryStats.summarize(cycle, SummaryRange.WholeCycle, uiState.records, uiState.estimate, uiState.logs, uiState.today)
        }

        Header(
            cycle = cycle,
            today = uiState.today,
            onPrevious = cycles.getOrNull(index + 1)?.let { older -> { onCycleChanged(older.start) } },
            onNext = cycles.getOrNull(index - 1)?.let { newer -> { onCycleChanged(newer.start) } },
        )
        LoggedDays(whole.loggedDays, whole.days.size)
        PrimaryScrollableTabRow(selectedTabIndex = range.ordinal, edgePadding = 16.dp) {
            SummaryRange.entries.forEach { option ->
                Tab(selected = option == range, onClick = { onRangeChanged(option) }, text = { Text(stringResource(option.labelRes())) })
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (summary.loggedDays == 0) {
                Text(stringResource(R.string.summary_empty), style = MaterialTheme.typography.bodyMedium)
                // summary-visuals: an empty current cycle is not a dead end.
                if (cycle.isCurrent) {
                    Button(onClick = { onOpenDailyLog(uiState.today) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.home_log_today))
                    }
                }
            } else {
                LevelsSection(summary)
                BodySections(summary.body)
                JournalSection(summary.journal, onOpenDailyLog)
                TopOptionsSection(summary)
            }
            // The current cycle has no length yet, so it cannot be excluded (PREDICTIONS §5.2). At the end: it is rarely used (summary-visuals).
            if (!cycle.isCurrent) ExcludeRow(excluded = cycle.start in uiState.excludedStarts, onExcludedChanged)
        }
    }
}

@Composable
private fun Header(cycle: CycleSummary, today: LocalDate, onPrevious: (() -> Unit)?, onNext: (() -> Unit)?) {
    // The year only when it is not the current one (history-tiles), so the dates fit in one line.
    val start = formatCompactDate(cycle.start, today)
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onPrevious?.invoke() }, enabled = onPrevious != null) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.summary_previous_cycle))
        }
        Text(
            text = when {
                !cycle.isCurrent -> pluralStringResource(
                    R.plurals.stats_past_cycle, cycle.lengthDays!!, start, formatCompactDate(cycle.end!!, today), cycle.lengthDays,
                )
                cycle.end != null -> stringResource(R.string.stats_current_range, start, formatCompactDate(cycle.end, today))
                else -> stringResource(R.string.stats_current_since, start)
            },
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        IconButton(onClick = { onNext?.invoke() }, enabled = onNext != null) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.summary_next_cycle))
        }
    }
}

/** One dot per logged day on 5 levels; days without a level stay blank (CYCLE_SUMMARY §2). */
@Composable
private fun LevelsSection(summary: RangeSummary) {
    val moodColor = MaterialTheme.colorScheme.primary
    val energyColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val moodLabels = stringArrayResource(R.array.mood_levels)
    val energyLabels = stringArrayResource(R.array.energy_levels)
    val moodSpoken = stringResource(R.string.summary_spoken_mood)
    val energySpoken = stringResource(R.string.summary_spoken_energy)
    // The chart is drawn, so screen readers get the same values as text.
    val spoken = summary.levels.filter { it.mood != null || it.energy != null }.joinToString(". ") { day ->
        listOfNotNull(
            formatShortDate(day.date),
            day.mood?.let { moodSpoken.format(moodLabels[it - 1]) },
            day.energy?.let { energySpoken.format(energyLabels[it - 1]) },
        ).joinToString(", ")
    }
    // No section without data (summary-visuals).
    if (spoken.isEmpty()) return

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.summary_levels_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .semantics { contentDescription = spoken },
        ) {
            val rows = 5
            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
            val rowHeight = size.height / (rows - 1)
            repeat(rows) { row ->
                val y = row * rowHeight
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), pathEffect = dash)
            }
            val step = size.width / summary.levels.size
            val radius = 5.dp.toPx()
            summary.levels.forEachIndexed { index, day: DayLevels ->
                val x = step * index + step / 2
                // Level 5 at the top, level 1 at the bottom; energy is drawn slightly to the right so both show.
                day.mood?.let { drawCircle(moodColor, radius, Offset(x - radius / 2, (rows - it) * rowHeight)) }
                day.energy?.let { drawCircle(energyColor, radius, Offset(x + radius / 2, (rows - it) * rowHeight)) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendDot(moodColor, stringResource(R.string.daily_log_mood_level))
            LegendDot(energyColor, stringResource(R.string.daily_log_energy_level))
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(10.dp).background(color, CircleShape))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

/** summary-visuals: the most logged options as bars, longest first; hidden without options. */
@Composable
private fun TopOptionsSection(summary: RangeSummary) {
    if (summary.topOptions.isEmpty()) return
    val most = summary.topOptions.maxOf { it.second }
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.summary_top_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        summary.topOptions.forEach { (option, count) ->
            val label = stringResource(optionLabelRes(option))
            val spoken = stringResource(R.string.summary_top_item, label, count)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken },
            ) {
                Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(0.4f))
                Box(modifier = Modifier.weight(0.5f).height(12.dp).background(trackColor, CircleShape)) {
                    Box(modifier = Modifier.fillMaxWidth(count.toFloat() / most).fillMaxHeight().background(barColor, CircleShape))
                }
                Text(count.toString(), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End, modifier = Modifier.weight(0.1f))
            }
        }
    }
}

/** summary-visuals: "12/28" over a progress bar; screen readers hear "Registraste 12 de 28 días". */
@Composable
private fun LoggedDays(logged: Int, days: Int) {
    val spoken = pluralStringResource(R.plurals.summary_logged_days, days, logged, days)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, bottom = 12.dp)
            .semantics(mergeDescendants = true) { contentDescription = spoken },
    ) {
        LinearProgressIndicator(
            progress = { if (days == 0) 0f else logged.toFloat() / days },
            modifier = Modifier.weight(1f),
            drawStopIndicator = {},
        )
        Text("$logged/$days", style = MaterialTheme.typography.labelLarge)
    }
}

private fun SummaryRange.labelRes(): Int = when (this) {
    SummaryRange.WholeCycle -> R.string.summary_tab_whole
    SummaryRange.Menstrual -> CyclePhase.Menstrual.nameRes()
    SummaryRange.Follicular -> CyclePhase.Follicular.nameRes()
    SummaryRange.Ovulation -> CyclePhase.Ovulation.nameRes()
    SummaryRange.Luteal -> CyclePhase.Luteal.nameRes()
}

/** "Excluir de la predicción" (PREDICTIONS §5.2): the whole row toggles, so it reads as one switch. */
@Composable
private fun ExcludeRow(excluded: Boolean, onExcludedChanged: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = excluded, role = Role.Switch, onValueChange = onExcludedChanged)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.summary_exclude), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = excluded, onCheckedChange = null)
    }
}

/**
 * "Temperatura basal", "Peso" and "Agua" (CYCLE_SUMMARY §4): each only with values in this range. The
 * charts are decorative; the text under each one says the numbers.
 */
@Composable
private fun BodySections(body: BodySummary) {
    val color = MaterialTheme.colorScheme.primary
    body.temperatureRange?.let { range ->
        BodySection(R.string.summary_temperature_title, stringResource(R.string.summary_temperature_range, formatFixed(range.first, 2), formatFixed(range.last, 2))) {
            LineChart(body.temperatures, color)
        }
    }
    val first = body.firstWeight
    val last = body.lastWeight
    if (first != null && last != null) {
        val single = body.weights.count { it != null } == 1
        val change = (if (last > first) "+" else "−") + formatFixed(kotlin.math.abs(last - first), 1)
        val spoken = when {
            single -> stringResource(R.string.summary_weight_single, formatFixed(first, 1))
            first == last -> stringResource(R.string.summary_weight_same, formatFixed(first, 1), formatFixed(last, 1))
            else -> stringResource(R.string.summary_weight_change, formatFixed(first, 1), formatFixed(last, 1), change)
        }
        // weight-headline: the change is what matters, so it is the big number; first and last go small.
        // With one weight, or no change, the weight itself is the headline.
        BodySection(
            title = R.string.summary_weight_title,
            text = if (single || first == last) null else stringResource(R.string.summary_weight_range, formatFixed(first, 1), formatFixed(last, 1)),
            headline = stringResource(R.string.summary_weight_headline, if (single || first == last) formatFixed(last, 1) else change),
            spoken = spoken,
        ) { LineChart(body.weights, color) }
    }
    body.waterAverageMl?.let { average ->
        val text = pluralStringResource(R.plurals.summary_water_average, body.waterDays, formatFixed(average / 100, 1), body.waterDays)
        BodySection(R.string.summary_water_title, text) { BarChart(body.water, color) }
    }
}

@Composable
private fun BodySection(
    @StringRes title: Int,
    text: String?,
    headline: String? = null,
    spoken: String? = null,
    chart: @Composable () -> Unit,
) {
    // With a headline, screen readers hear the whole sentence once instead of the loose numbers.
    val semantics = if (spoken != null) Modifier.semantics(mergeDescendants = true) { contentDescription = spoken } else Modifier
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = semantics) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).semantics { heading() })
            headline?.let { Text(it, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary) }
        }
        chart()
        text?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = if (headline != null) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified,
            )
        }
    }
}

/** One dot per logged day joined by a line, from the lowest value at the bottom to the highest at the top. */
@Composable
private fun LineChart(values: List<Int?>, color: Color) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier = Modifier.fillMaxWidth().height(120.dp)) {
        val points = values.withIndex().mapNotNull { (index, value) -> value?.let { index to it } }
        if (points.isEmpty()) return@Canvas
        val min = points.minOf { it.second }
        val max = points.maxOf { it.second }
        val radius = 4.dp.toPx()
        val step = size.width / values.size
        fun x(index: Int) = step * index + step / 2
        // A single value or a flat line sits in the middle.
        fun y(value: Int) = if (max == min) size.height / 2 else radius + (max - value).toFloat() / (max - min) * (size.height - 2 * radius)
        val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
        drawLine(gridColor, Offset(0f, radius), Offset(size.width, radius), pathEffect = dash)
        drawLine(gridColor, Offset(0f, size.height - radius), Offset(size.width, size.height - radius), pathEffect = dash)
        points.zipWithNext().forEach { (a, b) ->
            drawLine(color, Offset(x(a.first), y(a.second)), Offset(x(b.first), y(b.second)), strokeWidth = 2.dp.toPx())
        }
        points.forEach { (index, value) -> drawCircle(color, radius, Offset(x(index), y(value))) }
    }
}

/** One bar per logged day, proportional to the highest day. */
@Composable
private fun BarChart(values: List<Int?>, color: Color) {
    Canvas(modifier = Modifier.fillMaxWidth().height(120.dp)) {
        val max = values.filterNotNull().maxOrNull() ?: return@Canvas
        val step = size.width / values.size
        val barWidth = (step * 0.6f).coerceAtLeast(1f)
        values.forEachIndexed { index, value ->
            if (value == null) return@forEachIndexed
            val height = value.toFloat() / max * size.height
            drawRect(color, topLeft = Offset(step * index + (step - barWidth) / 2, size.height - height), size = Size(barWidth, height))
        }
    }
}

/** Fixed decimals the Spanish way: 3640, 2 → "36,40"; 660, 1 → "66,0". */
private fun formatFixed(value: Int, decimals: Int): String =
    java.math.BigDecimal(value).movePointLeft(decimals).setScale(decimals).toPlainString().replace('.', ',')

/** "Diario" (DAILY_LOG §11): this range's entries, newest first; tapping one opens that day's log. */
@Composable
private fun JournalSection(entries: List<JournalEntry>, onOpen: (LocalDate) -> Unit) {
    if (entries.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.daily_log_note), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        entries.forEach { entry ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = stringResource(R.string.summary_open_day)) { onOpen(entry.date) }
                    .padding(vertical = 8.dp),
            ) {
                Text(formatShortDate(entry.date), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(entry.title.ifEmpty { stringResource(R.string.journal_untitled) }, style = MaterialTheme.typography.bodyLarge)
                if (entry.text.isNotEmpty()) {
                    Text(entry.text, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
