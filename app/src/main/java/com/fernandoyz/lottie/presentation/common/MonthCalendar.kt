package com.fernandoyz.lottie.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.TextStyle as ComposeTextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.CyclePhase
import com.fernandoyz.lottie.domain.DayMark
import com.fernandoyz.lottie.presentation.calendar.nameRes
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.launch

private val spanish: Locale = Locale.forLanguageTag("es")
private val monthTitleFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", spanish)

/** "Marzo de 2026", as the month titles show it. */
internal fun monthTitle(month: YearMonth): String = month.format(monthTitleFormatter).replaceFirstChar { it.titlecase(spanish) }

private val firstPageMonth: YearMonth = YearMonth.of(1900, 1)
private const val PAGE_COUNT = 300 * 12 // 1900-2199

private fun pageOf(month: YearMonth): Int = (ChronoUnit.MONTHS.between(firstPageMonth, month).toInt()).coerceIn(0, PAGE_COUNT - 1)
private fun monthOf(page: Int): YearMonth = firstPageMonth.plusMonths(page.toLong())

/**
 * Month grid shared by the initial setup and the calendar screen. Weeks start on Monday (STAGE_3 §3).
 * Swiping changes month like book pages: finger to the right shows the previous month (STAGE_4 §6);
 * the arrows do the same. Days are tappable when [onDayClick] is not null (STAGE_4 §2). Today has a ring and
 * "Hoy" (CALENDAR_VIEW §1); [cycleDaysFor] adds the cycle day of each day (CALENDAR_VIEW §4).
 * [initialMonth] is read once; [onMonthChanged] reports the month that settles on screen.
 */
@Composable
fun MonthCalendar(
    initialMonth: YearMonth,
    today: LocalDate,
    marksFor: (YearMonth) -> Map<LocalDate, DayMark>,
    onMonthChanged: (YearMonth) -> Unit,
    onDayClick: ((LocalDate) -> Unit)?,
    modifier: Modifier = Modifier,
    onDayLongClick: ((LocalDate) -> Unit)? = null,
    ovulationDaysFor: (YearMonth) -> Set<LocalDate> = { emptySet() },
    fertileDaysFor: (YearMonth) -> Set<LocalDate> = { emptySet() },
    loggedDays: Set<LocalDate> = emptySet(),
    cycleDaysFor: (YearMonth) -> Map<LocalDate, Int> = { emptyMap() },
    phasesFor: (YearMonth) -> Map<LocalDate, CyclePhase> = { emptyMap() },
) {
    val pagerState = rememberPagerState(initialPage = pageOf(initialMonth)) { PAGE_COUNT }
    val scope = rememberCoroutineScope()
    val currentOnMonthChanged by rememberUpdatedState(onMonthChanged)
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { currentOnMonthChanged(monthOf(it)) }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.calendar_previous_month))
            }
            Text(
                text = monthOf(pagerState.currentPage).format(monthTitleFormatter).replaceFirstChar { it.titlecase(spanish) },
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
            IconButton(onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.calendar_next_month))
            }
        }
        WeekdayHeader()
        HorizontalPager(state = pagerState, verticalAlignment = Alignment.Top) { page ->
            val month = monthOf(page)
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

/**
 * One week row with the same day cells as the month grid (HOME §7.2). [days] are Monday to Sunday;
 * marks may come from two months when the week crosses one.
 */
@Composable
fun WeekStrip(
    days: List<LocalDate>,
    today: LocalDate,
    marksFor: (YearMonth) -> Map<LocalDate, DayMark>,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    ovulationDaysFor: (YearMonth) -> Set<LocalDate> = { emptySet() },
    fertileDaysFor: (YearMonth) -> Set<LocalDate> = { emptySet() },
    loggedDays: Set<LocalDate> = emptySet(),
    phasesFor: (YearMonth) -> Map<LocalDate, CyclePhase> = { emptyMap() },
    /** home-day-focus: the focused day (null: today) and the long press that opens its detail. */
    selectedDay: LocalDate? = null,
    onDayLongClick: ((LocalDate) -> Unit)? = null,
) {
    val months = days.map(YearMonth::from).distinct()
    val phases = months.flatMap { phasesFor(it).entries }.associate { it.key to it.value }
    val marks = months.flatMap { marksFor(it).entries }.associate { it.key to it.value }
    val ovulationDays = months.flatMap(ovulationDaysFor).toSet()
    val fertileDays = months.flatMap(fertileDaysFor).toSet()
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        WeekdayHeader()
        Row(modifier = Modifier.fillMaxWidth()) {
            days.forEach { date ->
                Box(modifier = Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                    DayCell(
                        date = date,
                        mark = marks[date],
                        isToday = date == today,
                        isOvulation = date in ovulationDays,
                        isFertile = date in fertileDays,
                        isLogged = date in loggedDays,
                        cycleDay = null,
                        phase = phases[date],
                        onClick = { onDayClick(date) },
                        onLongClick = onDayLongClick?.let { { it(date) } },
                        isSelected = if (selectedDay != null || onDayLongClick != null) date == (selectedDay ?: today) else null,
                    )
                }
            }
        }
    }
}

@Composable
internal fun WeekdayHeader() {
    Row(modifier = Modifier.fillMaxWidth()) {
        DayOfWeek.entries.forEach { dayOfWeek ->
            Text(
                text = dayOfWeek.getDisplayName(TextStyle.NARROW, spanish).uppercase(spanish),
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
internal fun MonthGrid(
    month: YearMonth,
    marks: Map<LocalDate, DayMark>,
    ovulationDays: Set<LocalDate>,
    fertileDays: Set<LocalDate>,
    loggedDays: Set<LocalDate>,
    today: LocalDate,
    cycleDays: Map<LocalDate, Int>,
    phases: Map<LocalDate, CyclePhase>,
    onDayClick: ((LocalDate) -> Unit)?,
    onDayLongClick: ((LocalDate) -> Unit)?,
) {
    val leadingBlanks = month.atDay(1).dayOfWeek.value - DayOfWeek.MONDAY.value
    val cells: List<LocalDate?> = List(leadingBlanks) { null } + (1..month.lengthOfMonth()).map(month::atDay)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        cells.chunked(7).forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    Box(modifier = Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                        if (date != null) {
                            DayCell(
                                date = date,
                                mark = marks[date],
                                isToday = date == today,
                                isOvulation = date in ovulationDays,
                                isFertile = date in fertileDays,
                                isLogged = date in loggedDays,
                                cycleDay = cycleDays[date],
                                phase = phases[date],
                                onClick = onDayClick?.let { click -> { click(date) } },
                                onLongClick = onDayLongClick?.let { longClick -> { longClick(date) } },
                            )
                        }
                    }
                }
                repeat(7 - week.size) { Box(modifier = Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    mark: DayMark?,
    isToday: Boolean,
    isOvulation: Boolean,
    isFertile: Boolean,
    isLogged: Boolean,
    cycleDay: Int?,
    phase: CyclePhase?,
    onClick: (() -> Unit)?,
    onLongClick: (() -> Unit)?,
    /** home-day-focus: null where days cannot be selected (the month calendar). */
    isSelected: Boolean? = null,
) {
    val primary = MaterialTheme.colorScheme.primary
    val markDescription = when (mark) {
        DayMark.Registered -> stringResource(R.string.calendar_day_registered, formatLongDate(date))
        DayMark.Upcoming -> stringResource(R.string.calendar_day_upcoming, formatLongDate(date))
        DayMark.Estimated -> stringResource(R.string.calendar_day_estimated, formatLongDate(date))
        null -> formatLongDate(date)
    }
    val phaseDescription = when {
        isOvulation -> stringResource(R.string.calendar_day_ovulation, markDescription)
        isFertile -> stringResource(R.string.calendar_day_fertile, markDescription)
        else -> markDescription
    }
    // Follicular and luteal are spoken too, so the colour is not the only cue (PHASE_COLORS §2).
    val spokenPhase = when (phase) {
        CyclePhase.Follicular, CyclePhase.Luteal -> stringResource(R.string.calendar_day_phase, phaseDescription, stringResource(phase.nameRes()).lowercase())
        else -> phaseDescription
    }
    val loggedDescription = if (isLogged) stringResource(R.string.calendar_day_logged, spokenPhase) else spokenPhase
    val description = if (isToday) stringResource(R.string.calendar_day_today, loggedDescription) else loggedDescription
    val fertileBackground = MaterialTheme.colorScheme.tertiaryContainer
    val detailLabel = stringResource(R.string.calendar_day_detail_action)
    val interactive = onClick != null || onLongClick != null
    val textColor = when (mark) {
        DayMark.Registered -> MaterialTheme.colorScheme.onPrimary
        DayMark.Upcoming -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> phase?.let { phaseColor(it) } ?: Color.Unspecified
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            // home-day-focus: the focused week day sits on a soft tile, behind its marks.
            .then(if (isSelected == true) Modifier.background(MaterialTheme.colorScheme.secondaryContainer, SelectedShape) else Modifier)
            .then(
                if (interactive) {
                    Modifier.combinedClickable(onClick = { onClick?.invoke() }, onLongClick = onLongClick)
                } else {
                    Modifier
                },
            )
            .clearAndSetSemantics {
                contentDescription = description
                if (onClick != null) {
                    role = Role.Button
                    onClick { onClick(); true }
                }
                if (onLongClick != null) onLongClick(label = detailLabel) { onLongClick(); true }
                if (isSelected != null) selected = isSelected
            },
        contentAlignment = Alignment.Center,
    ) {
        // Cells are fixed squares: the text grows only up to a cap, and the cycle day hides when it would touch the number.
        CappedFontScale(DAY_CELL_MAX_FONT_SCALE) {
            DayCellLayout(
                background = {
                    // today-ring: a thin ring around today; with a mark it sits outside it, with a gap, like a halo.
                    // Only the number, in bold, so it also fits with a large font; screen readers still hear "hoy".
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(1.dp)
                            .then(if (isToday) Modifier.border(TODAY_RING_WIDTH, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                            .padding(if (isToday && (mark != null || isFertile)) TODAY_RING_WIDTH + TODAY_RING_GAP else 1.dp)
                            .then(if (isFertile && mark == null) Modifier.background(fertileBackground, CircleShape) else Modifier)
                            .dayMark(mark, primary, MaterialTheme.colorScheme.primaryContainer),
                    ) {
                        Row(
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            if (isLogged) Dot(MaterialTheme.colorScheme.loggedDot)
                            if (isOvulation) Dot(MaterialTheme.colorScheme.ovulationDot)
                        }
                    }
                },
                center = {
                    Text(
                        text = date.dayOfMonth.toString(),
                        color = textColor,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isToday) FontWeight.Bold else null,
                    )
                },
                badge = {
                    if (cycleDay != null) {
                        Text(
                            text = cycleDay.toString(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                },
            )
        }
    }
}

/** Day cells grow their text up to this scale; above it the number would no longer fit the square. */
private const val DAY_CELL_MAX_FONT_SCALE = 1.3f

/**
 * A day cell: [background] fills the cell, [center] (the day number) sits in the middle and [badge]
 * (the cycle day) in the top start corner. The badge is left out when its box would overlap the
 * center's box, which happens with large fonts or narrow cells.
 */
@Composable
internal fun DayCellLayout(
    background: @Composable () -> Unit,
    center: @Composable () -> Unit,
    badge: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(contents = listOf(background, center, badge), modifier = modifier) { measurables, constraints ->
        val (backgroundMeasurables, centerMeasurables, badgeMeasurables) = measurables
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val backgroundPlaceables = backgroundMeasurables.map { it.measure(constraints) }
        val centerPlaceables = centerMeasurables.map { it.measure(loose) }
        val badgePlaceables = badgeMeasurables.map { it.measure(loose) }
        val width = backgroundPlaceables.maxOfOrNull { it.width } ?: constraints.minWidth
        val height = backgroundPlaceables.maxOfOrNull { it.height } ?: constraints.minHeight
        val centerWidth = centerPlaceables.maxOfOrNull { it.width } ?: 0
        val centerHeight = centerPlaceables.maxOfOrNull { it.height } ?: 0
        val centerLeft = (width - centerWidth) / 2
        val centerTop = (height - centerHeight) / 2
        layout(width, height) {
            backgroundPlaceables.forEach { it.place(0, 0) }
            centerPlaceables.forEach { it.place((width - it.width) / 2, (height - it.height) / 2) }
            // Boxes at the top start corner overlap the centered box when they reach it on both axes.
            badgePlaceables
                .filter { centerWidth == 0 || it.width <= centerLeft || it.height <= centerTop }
                .forEach { it.place(0, 0) }
        }
    }
}

/** Day-number colour per phase (PHASE_COLORS §1); menstrual days keep their own mark. Theme colours until the design stage. */
@Composable
private fun phaseColor(phase: CyclePhase): Color = when (phase) {
    CyclePhase.Follicular -> MaterialTheme.colorScheme.secondary
    CyclePhase.Ovulation -> MaterialTheme.colorScheme.tertiary
    CyclePhase.Luteal -> MaterialTheme.colorScheme.primary
    CyclePhase.Menstrual -> Color.Unspecified
}

@Composable
private fun Dot(color: Color) {
    Box(modifier = Modifier.size(6.dp).background(color, CircleShape))
}

private fun Modifier.dayMark(mark: DayMark?, primary: Color, primaryContainer: Color): Modifier = when (mark) {
    DayMark.Registered -> background(primary, CircleShape)
    DayMark.Upcoming -> background(primaryContainer, CircleShape).border(2.dp, primary, CircleShape)
    DayMark.Estimated -> border(2.dp, primary, CircleShape)
    null -> this
}

/** Legend for the marks the calendar can show. */
@Composable
fun CalendarLegend(modifier: Modifier = Modifier, showEstimated: Boolean = true) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LegendRow(mark = DayMark.Registered, label = stringResource(R.string.calendar_legend_registered))
        LegendRow(mark = DayMark.Upcoming, label = stringResource(R.string.calendar_legend_upcoming))
        if (showEstimated) {
            LegendRow(mark = DayMark.Estimated, label = stringResource(R.string.calendar_legend_estimated))
            PhaseLegendRow(CyclePhase.Follicular, stringResource(R.string.calendar_legend_follicular))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(modifier = Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                    Box(modifier = Modifier.size(6.dp).background(MaterialTheme.colorScheme.ovulationDot, CircleShape))
                }
                Text(text = stringResource(R.string.calendar_legend_ovulation), style = MaterialTheme.typography.bodyMedium)
            }
            PhaseLegendRow(CyclePhase.Luteal, stringResource(R.string.calendar_legend_luteal))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(modifier = Modifier.size(18.dp).background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape))
                Text(text = stringResource(R.string.calendar_legend_fertile), style = MaterialTheme.typography.bodyMedium)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(modifier = Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                    Box(modifier = Modifier.size(6.dp).background(MaterialTheme.colorScheme.loggedDot, CircleShape))
                }
                Text(text = stringResource(R.string.calendar_legend_logged), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** A sample day number in the phase colour (PHASE_COLORS §2). */
@Composable
private fun PhaseLegendRow(phase: CyclePhase, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.size(18.dp), contentAlignment = Alignment.Center) {
            Text(text = "15", color = phaseColor(phase), style = MaterialTheme.typography.labelMedium)
        }
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun LegendRow(mark: DayMark, label: String) {
    val swatch = Modifier.dayMark(mark, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.size(18.dp).then(swatch))
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
    }
}

/** No extra line spacing above or below the glyphs. */
private fun ComposeTextStyle.tight(): ComposeTextStyle = copy(
    lineHeight = fontSize,
    lineHeightStyle = LineHeightStyle(alignment = LineHeightStyle.Alignment.Center, trim = LineHeightStyle.Trim.Both),
)

private val TODAY_RING_WIDTH = 2.dp
private val TODAY_RING_GAP = 2.dp
private val SelectedShape = CircleShape

/**
 * micro-interactions: the ovulation dot in the strong primary colour, readable on the fertile background;
 * the daily-log dot in a neutral grey, so the two never look alike. Theme colours until the design stage.
 */
internal val ColorScheme.ovulationDot: Color get() = primary
internal val ColorScheme.loggedDot: Color get() = outline
