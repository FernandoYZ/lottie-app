package com.fernandoyz.lottie.presentation.calendar

import com.fernandoyz.lottie.presentation.common.LocalNavBarSpace
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.semantics.text
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.CalendarNavigation
import com.fernandoyz.lottie.domain.ContraceptionMark
import com.fernandoyz.lottie.domain.CyclePhase
import com.fernandoyz.lottie.domain.DayMark
import com.fernandoyz.lottie.presentation.common.CappedFontScale
import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.presentation.common.ovulationDot
import com.fernandoyz.lottie.presentation.common.MonthGrid
import com.fernandoyz.lottie.presentation.common.drawDashedCircle
import com.fernandoyz.lottie.presentation.common.WeekdayHeader
import com.fernandoyz.lottie.presentation.common.monthTitle
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

/**
 * "Mes" (CALENDAR_VIEW §6.2): the months one under another, each with its title. The weekday row stays
 * fixed above the list while it scrolls. Day cells are the same as before, so taps and editing do not change.
 */
@Composable
fun MonthList(
    months: List<YearMonth>,
    state: LazyListState,
    today: LocalDate,
    marksFor: (YearMonth) -> Map<LocalDate, DayMark>,
    onDayClick: (LocalDate) -> Unit,
    onDayLongClick: (LocalDate) -> Unit,
    ovulationDaysFor: (YearMonth) -> Set<LocalDate>,
    fertileDaysFor: (YearMonth) -> Set<LocalDate>,
    logs: Map<LocalDate, DailyLog>,
    phasesFor: (YearMonth) -> Map<LocalDate, CyclePhase>,
    modifier: Modifier = Modifier,
    bottomPadding: Int = 96,
    contraceptionMarks: Map<LocalDate, ContraceptionMark> = emptyMap(),
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        WeekdayHeader()
        LazyColumn(
            state = state,
            verticalArrangement = Arrangement.spacedBy(24.dp),
            contentPadding = PaddingValues(bottom = bottomPadding.dp + LocalNavBarSpace.current),
        ) {
            items(months, key = { it.toString() }) { month ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val title = monthTitle(month)
                    Text(
                        text = buildAnnotatedString {
                            append(title.substringBefore(" "))
                            withStyle(MaterialTheme.typography.labelLarge.toSpanStyle().copy(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                                append("  " + month.year)
                            }
                        },
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(horizontal = 4.dp).clearAndSetSemantics { heading(); text = AnnotatedString(title) },
                    )
                    MonthGrid(
                        month = month,
                        marks = marksFor(month),
                        ovulationDays = ovulationDaysFor(month),
                        fertileDays = fertileDaysFor(month),
                        logs = logs,
                        today = today,
                        phases = phasesFor(month),
                        onDayClick = onDayClick,
                        onDayLongClick = onDayLongClick,
                        contraceptionMarks = contraceptionMarks,
                    )
                }
            }
        }
    }
}

/** "Año" (CALENDAR_VIEW §6.4): twelve mini months per year in three columns; tapping one opens it in "Mes". */
@Composable
fun YearList(
    years: List<Int>,
    state: LazyListState,
    today: LocalDate,
    marksFor: (YearMonth) -> Map<LocalDate, DayMark>,
    ovulationDaysFor: (YearMonth) -> Set<LocalDate>,
    onMonthClick: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
) {
    // smooth-ui: the 31 day numbers are laid out once for every mini month; each month only draws them.
    val days = rememberMiniDayLayouts()
    val colors = MiniColors(
        primary = MaterialTheme.colorScheme.primary,
        onPrimary = MaterialTheme.colorScheme.onPrimary,
        outline = MaterialTheme.colorScheme.outline,
        day = MaterialTheme.colorScheme.onSurfaceVariant,
        ovulation = MaterialTheme.colorScheme.ovulationDot,
    )
    LazyColumn(
        state = state,
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(24.dp),
        contentPadding = PaddingValues(bottom = 96.dp + LocalNavBarSpace.current),
    ) {
        items(years, key = { it }) { year ->
            Column(verticalArrangement = Arrangement.spacedBy(YEAR_GAP)) {
                Text(year.toString(), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                (1..12).chunked(YearGrid.COLUMNS).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(YEAR_GAP)) {
                        row.forEach { monthNumber ->
                            val month = YearMonth.of(year, monthNumber)
                            MiniMonth(
                                month = month,
                                marks = marksFor(month),
                                ovulationDays = ovulationDaysFor(month),
                                today = today,
                                days = days,
                                colors = colors,
                                onClick = { onMonthClick(month) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The sizes [YearList] lays out with, for a list [width] pixels wide (see [YearGrid]). */
@Composable
internal fun rememberYearGridMetrics(width: Float): YearGridMetrics {
    val density = LocalDensity.current
    val header = MaterialTheme.typography.headlineSmall.lineHeight
    val title = MaterialTheme.typography.labelLarge.lineHeight
    return remember(density, width, header, title) {
        with(density) {
            // The month name grows at most to MINI_TITLE_MAX_FONT_SCALE, like CappedFontScale does.
            val titleScale = minOf(fontScale, MINI_TITLE_MAX_FONT_SCALE) / fontScale
            YearGridMetrics(
                width = width,
                header = header.toPx(),
                gap = YEAR_GAP.toPx(),
                padding = MINI_PADDING.toPx(),
                title = title.toPx() * titleScale,
                titleGap = MINI_GAP.toPx(),
                weekGap = MINI_GAP.toPx(),
            )
        }
    }
}

private val YEAR_GAP = 12.dp
private val MINI_PADDING = 4.dp
private val MINI_GAP = 2.dp
private val MINI_DAY_SIZE = 14.dp
private val MINI_MARK_STROKE = 1.dp
private val MINI_OVULATION_SIZE = 3.dp
private const val MINI_TITLE_MAX_FONT_SCALE = 1.2f
private const val MINI_DAY_MAX_FONT_SCALE = 1f

private class MiniColors(val primary: Color, val onPrimary: Color, val outline: Color, val day: Color, val ovulation: Color)

/** "1" to "31" at 7sp, laid out once; the font grows at most to [MINI_DAY_MAX_FONT_SCALE]. */
@Composable
private fun rememberMiniDayLayouts(): List<TextLayoutResult> {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val density = LocalDensity.current
    val base = LocalTextStyle.current
    return remember(measurer, density, base) {
        val capped = Density(density.density, minOf(density.fontScale, MINI_DAY_MAX_FONT_SCALE))
        val style = base.merge(TextStyle(fontSize = 7.sp, lineHeight = 7.sp, textAlign = TextAlign.Center))
        (1..31).map { measurer.measure(it.toString(), style, maxLines = 1, softWrap = false, density = capped) }
    }
}

@Composable
private fun MiniMonth(
    month: YearMonth,
    marks: Map<LocalDate, DayMark>,
    ovulationDays: Set<LocalDate>,
    today: LocalDate,
    days: List<TextLayoutResult>,
    colors: MiniColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isCurrent = YearMonth.from(today) == month
    val description = miniMonthDescription(month, marks)

    // One button for screen readers: the month and its menstruations (CALENDAR_VIEW §6.4).
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                onClick { onClick(); true }
            }
            .padding(MINI_PADDING),
        verticalArrangement = Arrangement.spacedBy(MINI_GAP),
    ) {
        // micro-interactions: with a large system font the month name stays on one line ("Septiembre"),
        // and the tiny day numbers keep their size so they never run together; the whole month is one
        // button for screen readers, and tapping it opens the readable month view.
        CappedFontScale(MINI_TITLE_MAX_FONT_SCALE) {
            Text(
                text = monthTitle(month).substringBefore(" "),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                color = if (isCurrent) colors.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
            )
        }
        MiniWeeks(month, marks, ovulationDays, today, days, colors)
    }
}

/**
 * The days of a mini month drawn on one canvas (smooth-ui): square cells, seven per week, 2dp between weeks.
 * The same marks as before: a filled circle for menstruation, a ring for an estimate, an outline ring for
 * today and a dot for ovulation.
 */
@Composable
private fun MiniWeeks(
    month: YearMonth,
    marks: Map<LocalDate, DayMark>,
    ovulationDays: Set<LocalDate>,
    today: LocalDate,
    days: List<TextLayoutResult>,
    colors: MiniColors,
) {
    val weeks = YearGrid.weekRows(month)
    val blanks = YearGrid.leadingBlanks(month)
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val width = constraints.maxWidth
                val height = (weeks * (width / 7f) + (weeks - 1) * MINI_GAP.toPx()).roundToInt()
                val placeable = measurable.measure(Constraints.fixed(width, height))
                layout(width, height) { placeable.place(0, 0) }
            }
            .drawBehind {
                val cell = size.width / 7f
                val gap = MINI_GAP.toPx()
                val radius = minOf(MINI_DAY_SIZE.toPx(), cell) / 2
                val stroke = Stroke(MINI_MARK_STROKE.toPx())
                val ringRadius = radius - stroke.width / 2
                val dotRadius = MINI_OVULATION_SIZE.toPx() / 2
                for (day in 1..month.lengthOfMonth()) {
                    val date = month.atDay(day)
                    val slot = blanks + day - 1
                    val centre = Offset((slot % 7 + 0.5f) * cell, (slot / 7) * (cell + gap) + cell / 2)
                    val mark = marks[date]
                    val registered = mark == DayMark.Registered || mark == DayMark.Upcoming
                    if (registered) drawCircle(colors.primary, radius, centre)
                    if (mark == DayMark.Estimated) drawDashedCircle(colors.primary, ringRadius, centre, stroke.width)
                    if (date == today) drawCircle(colors.primary, ringRadius, centre, style = stroke)
                    val text = days[day - 1]
                    drawText(
                        textLayoutResult = text,
                        color = if (registered) colors.onPrimary else colors.day,
                        topLeft = Offset(centre.x - text.size.width / 2f, centre.y - text.size.height / 2f),
                    )
                    if (date in ovulationDays) {
                        drawCircle(colors.ovulation, dotRadius, Offset(centre.x, centre.y + radius - dotRadius))
                    }
                }
            },
    )
}

/** "Marzo de 2026: menstruación del 3 al 7, estimada del 30 al 31", or "sin menstruación". */
@Composable
private fun miniMonthDescription(month: YearMonth, marks: Map<LocalDate, DayMark>): String {
    val summary = CalendarNavigation.describe(marks)
    val parts = summary.registered.map { rangeText(it, R.string.calendar_year_registered_day, R.string.calendar_year_registered_range) } +
        summary.estimated.map { rangeText(it, R.string.calendar_year_estimated_day, R.string.calendar_year_estimated_range) }
    val details = parts.joinToString(", ").ifEmpty { stringResource(R.string.calendar_year_no_menstruation) }
    return stringResource(R.string.calendar_year_month, monthTitle(month), details)
}

@Composable
private fun rangeText(range: IntRange, single: Int, span: Int): String =
    if (range.first == range.last) stringResource(single, range.first) else stringResource(span, range.first, range.last)
