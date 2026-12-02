package com.fernandoyz.lottie.presentation.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.CalendarNavigation
import com.fernandoyz.lottie.domain.CyclePhase
import com.fernandoyz.lottie.domain.DayMark
import com.fernandoyz.lottie.presentation.common.CappedFontScale
import com.fernandoyz.lottie.presentation.common.ovulationDot
import com.fernandoyz.lottie.presentation.common.MonthGrid
import com.fernandoyz.lottie.presentation.common.WeekdayHeader
import com.fernandoyz.lottie.presentation.common.monthTitle
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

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
    loggedDays: Set<LocalDate>,
    cycleDaysFor: (YearMonth) -> Map<LocalDate, Int>,
    phasesFor: (YearMonth) -> Map<LocalDate, CyclePhase>,
    modifier: Modifier = Modifier,
    bottomPadding: Int = 96,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        WeekdayHeader()
        LazyColumn(
            state = state,
            verticalArrangement = Arrangement.spacedBy(24.dp),
            contentPadding = PaddingValues(bottom = bottomPadding.dp),
        ) {
            items(months, key = { it.toString() }) { month ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = monthTitle(month),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                    MonthGrid(
                        month = month,
                        marks = marksFor(month),
                        ovulationDays = ovulationDaysFor(month),
                        fertileDays = fertileDaysFor(month),
                        loggedDays = loggedDays,
                        today = today,
                        cycleDays = cycleDaysFor(month),
                        phases = phasesFor(month),
                        onDayClick = onDayClick,
                        onDayLongClick = onDayLongClick,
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
    LazyColumn(
        state = state,
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(24.dp),
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        items(years, key = { it }) { year ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(year.toString(), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                (1..12).chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { monthNumber ->
                            val month = YearMonth.of(year, monthNumber)
                            MiniMonth(
                                month = month,
                                marks = marksFor(month),
                                ovulationDays = ovulationDaysFor(month),
                                today = today,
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

@Composable
private fun MiniMonth(
    month: YearMonth,
    marks: Map<LocalDate, DayMark>,
    ovulationDays: Set<LocalDate>,
    today: LocalDate,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isCurrent = YearMonth.from(today) == month
    val description = miniMonthDescription(month, marks)
    val primary = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.outline
    val ovulationColor = MaterialTheme.colorScheme.ovulationDot
    val leadingBlanks = month.atDay(1).dayOfWeek.value - DayOfWeek.MONDAY.value
    val cells: List<LocalDate?> = List(leadingBlanks) { null } + (1..month.lengthOfMonth()).map(month::atDay)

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
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        // micro-interactions: with a large system font the month name stays on one line ("Septiembre"),
        // and the tiny day numbers keep their size so they never run together; the whole month is one
        // button for screen readers, and tapping it opens the readable month view.
        CappedFontScale(MINI_TITLE_MAX_FONT_SCALE) {
            Text(
                text = monthTitle(month).substringBefore(" "),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                color = if (isCurrent) primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
            )
        }
        CappedFontScale(MINI_DAY_MAX_FONT_SCALE) { MiniWeeks(cells, marks, ovulationDays, today, primary, outline, ovulationColor) }
    }
}

private const val MINI_TITLE_MAX_FONT_SCALE = 1.2f
private const val MINI_DAY_MAX_FONT_SCALE = 1f

@Composable
private fun MiniWeeks(
    cells: List<LocalDate?>,
    marks: Map<LocalDate, DayMark>,
    ovulationDays: Set<LocalDate>,
    today: LocalDate,
    primary: Color,
    outline: Color,
    ovulationColor: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        cells.chunked(7).forEach { week ->
            Row {
                week.forEach { date ->
                    Box(modifier = Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                        if (date != null) MiniDay(date, marks[date], date in ovulationDays, date == today, primary, outline, ovulationColor)
                    }
                }
                repeat(7 - week.size) { Box(modifier = Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun MiniDay(date: LocalDate, mark: DayMark?, ovulation: Boolean, isToday: Boolean, primary: Color, outline: Color, ovulationColor: Color) {
    val registered = mark == DayMark.Registered || mark == DayMark.Upcoming
    Box(
        modifier = Modifier
            .size(14.dp)
            .then(if (registered) Modifier.background(primary, CircleShape) else Modifier)
            .then(if (mark == DayMark.Estimated) Modifier.border(1.dp, primary, CircleShape) else Modifier)
            .then(if (isToday) Modifier.border(1.dp, outline, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = date.dayOfMonth.toString(),
            fontSize = 7.sp,
            lineHeight = 7.sp,
            textAlign = TextAlign.Center,
            color = if (registered) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (ovulation) {
            Box(modifier = Modifier.align(Alignment.BottomCenter).size(3.dp).background(ovulationColor, CircleShape))
        }
    }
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
