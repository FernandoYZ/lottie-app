package com.fernandoyz.lottie.presentation.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.animation.animateColorAsState
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.ripple
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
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
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.ui.theme.Plum
import kotlin.math.roundToInt
import com.fernandoyz.lottie.domain.ContraceptionMark
import com.fernandoyz.lottie.domain.CyclePhase
import com.fernandoyz.lottie.domain.DayMark
import com.fernandoyz.lottie.domain.DaySymbol
import com.fernandoyz.lottie.domain.daySymbol
import com.fernandoyz.lottie.domain.loggedCategories
import com.fernandoyz.lottie.domain.model.DailyLog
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
 * "Hoy" (CALENDAR_VIEW §1).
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
    logs: Map<LocalDate, DailyLog> = emptyMap(),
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
            IconButton(
                onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } },
                modifier = Modifier.testTag(CALENDAR_PREVIOUS_MONTH_TAG),
            ) {
                Icon(painterResource(R.drawable.ic_solar_alt_arrow_left_linear), contentDescription = stringResource(R.string.calendar_previous_month))
            }
            Text(
                text = monthOf(pagerState.currentPage).format(monthTitleFormatter).replaceFirstChar { it.titlecase(spanish) },
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
            IconButton(
                onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } },
                modifier = Modifier.testTag(CALENDAR_NEXT_MONTH_TAG),
            ) {
                Icon(painterResource(R.drawable.ic_solar_alt_arrow_right_linear), contentDescription = stringResource(R.string.calendar_next_month))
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
                logs = logs,
                today = today,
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
    /** week-discs: what was logged, shown as discs under each day. */
    logs: Map<LocalDate, DailyLog> = emptyMap(),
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
    val selectable = selectedDay != null || onDayLongClick != null
    val selectedIndex = if (selectable) days.indexOf(selectedDay ?: today) else -1
    val haptics = LocalHapticFeedback.current
    // week-phase: the chosen day fills with its phase's strong colour, the same as the ring marker.
    val selectedDate = days.getOrNull(selectedIndex)
    val selectedColor = selectedDate?.let { date ->
        when {
            marks[date] == DayMark.Registered || marks[date] == DayMark.Upcoming -> MaterialTheme.colorScheme.primary
            date in ovulationDays || date in fertileDays -> MaterialTheme.colorScheme.tertiary
            else -> when (phases[date]) {
                CyclePhase.Follicular -> MaterialTheme.colorScheme.secondary
                CyclePhase.Ovulation -> MaterialTheme.colorScheme.tertiary
                CyclePhase.Luteal -> Plum
                CyclePhase.Menstrual, null -> MaterialTheme.colorScheme.primary
            }
        }
    } ?: MaterialTheme.colorScheme.primary
    val tileColor by animateColorAsState(selectedColor, label = "week selection")
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        WeekdayHeader()
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (selectedIndex >= 0) SelectionTile(index = selectedIndex, weekKey = days.first(), cellSize = maxWidth / days.size, color = tileColor)
            Row(modifier = Modifier.fillMaxWidth()) {
                days.forEach { date ->
                    Box(modifier = Modifier.weight(1f).height(DAY_HEIGHT), contentAlignment = Alignment.Center) {
                        DayCell(
                            date = date,
                            mark = marks[date],
                            isToday = date == today,
                            isOvulation = date in ovulationDays,
                            isFertile = date in fertileDays,
                            phase = phases[date],
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                onDayClick(date)
                            },
                            onLongClick = onDayLongClick?.let { { it(date) } },
                            isSelected = if (selectable) date == (selectedDay ?: today) else null,
                            underDay = { LogDiscs(logs[date]) },
                            hasLog = logs[date]?.loggedCategories(LocalHideSexualContent.current)?.isNotEmpty() == true,
                        )
                    }
                }
            }
        }
    }
}

/**
 * home-day-focus: the soft round tile behind the focused week day. It slides with a light spring
 * from the previous day; a new week ([weekKey]) places it without sliding across.
 */
@Composable
private fun SelectionTile(index: Int, weekKey: LocalDate, cellSize: Dp, color: Color) {
    val position = remember(weekKey) { Animatable(index.toFloat()) }
    LaunchedEffect(weekKey, index) {
        position.animateTo(index.toFloat(), spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow))
    }
    Box(
        modifier = Modifier
            .offset { IntOffset((position.value * cellSize.toPx() + (cellSize - DAY_CIRCLE_SIZE).toPx() / 2).roundToInt(), 0) }
            .size(DAY_CIRCLE_SIZE)
            .padding(1.dp)
            .background(color, CircleShape),
    )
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
    logs: Map<LocalDate, DailyLog>,
    today: LocalDate,
    phases: Map<LocalDate, CyclePhase>,
    onDayClick: ((LocalDate) -> Unit)?,
    onDayLongClick: ((LocalDate) -> Unit)?,
    contraceptionMarks: Map<LocalDate, ContraceptionMark> = emptyMap(),
) {
    val hideSexualContent = LocalHideSexualContent.current
    val leadingBlanks = month.atDay(1).dayOfWeek.value - DayOfWeek.MONDAY.value
    val cells: List<LocalDate?> = List(leadingBlanks) { null } + (1..month.lengthOfMonth()).map(month::atDay)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        cells.chunked(7).forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    Box(modifier = Modifier.weight(1f).height(DAY_HEIGHT), contentAlignment = Alignment.Center) {
                        if (date != null) {
                            val contraception = contraceptionMarks[date]
                            // Its own chip already shows a contraceptive logged as done.
                            val log = logs[date]?.let { if (contraception == ContraceptionMark.Done) it.copy(contraception = false) else it }
                            val symbol = log?.daySymbol(hideSexualContent)
                            DayCell(
                                date = date,
                                mark = marks[date],
                                isToday = date == today,
                                isOvulation = date in ovulationDays,
                                isFertile = date in fertileDays,
                                phase = phases[date],
                                onClick = onDayClick?.let { click -> { click(date) } },
                                onLongClick = onDayLongClick?.let { longClick -> { longClick(date) } },
                                contraception = contraception,
                                hasLog = symbol != null,
                                underDay = { symbol?.let { DaySymbolMark(it) } },
                            )
                            // On the circle's upper right edge, outside the cell, which clips its content.
                            contraception?.let { ContraceptionBadge(it, Modifier.align(Alignment.TopCenter).offset(x = 14.dp, y = (-3).dp)) }
                        }
                    }
                }
                repeat(7 - week.size) { Box(modifier = Modifier.weight(1f)) }
            }
        }
    }
}

const val CALENDAR_PREVIOUS_MONTH_TAG = "calendar_previous_month"
const val CALENDAR_NEXT_MONTH_TAG = "calendar_next_month"

/** e2e: one tag per date, such as "day_2026-11-02". */
fun dayTestTag(date: LocalDate): String = "day_$date"

@Composable
private fun DayCell(
    date: LocalDate,
    mark: DayMark?,
    isToday: Boolean,
    isOvulation: Boolean,
    isFertile: Boolean,
    phase: CyclePhase?,
    onClick: (() -> Unit)?,
    onLongClick: (() -> Unit)?,
    /** home-day-focus: null where days cannot be selected (the month calendar). */
    isSelected: Boolean? = null,
    /** contraception-calendar: only described here; the grid draws its chip. */
    contraception: ContraceptionMark? = null,
    hasLog: Boolean = false,
    /** Shown under the day's circle: Home's discs or the month's symbol. The whole column is the button. */
    underDay: @Composable () -> Unit,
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
    val loggedDescription = if (hasLog) stringResource(R.string.calendar_day_logged, spokenPhase) else spokenPhase
    val contraceptionDescription = if (contraception != null) {
        stringResource(R.string.calendar_day_contraception, loggedDescription, stringResource(contraception.textRes()).replaceFirstChar { it.lowercase() })
    } else {
        loggedDescription
    }
    val description = if (isToday) stringResource(R.string.calendar_day_today, contraceptionDescription) else contraceptionDescription
    val fertileBackground = MaterialTheme.colorScheme.tertiaryContainer
    val detailLabel = stringResource(R.string.calendar_day_detail_action)
    val interactive = onClick != null || onLongClick != null
    val interactionSource = remember { MutableInteractionSource() }
    // week-phase: the chosen week day sits on the sliding tile, so it drops its own fills and turns white.
    val onTile = isSelected == true
    val textColor = if (onTile) Color.White else when (mark) {
        DayMark.Registered -> MaterialTheme.colorScheme.onPrimary
        DayMark.Upcoming -> MaterialTheme.colorScheme.onPrimaryContainer
        // Today is a bold rose number, never a ring, so it never clashes with a fill; screen readers hear "hoy".
        else -> if (isToday) primary else phase?.let { phaseColor(it) } ?: Color.Unspecified
    }
    // The icon sits on the day's own fill: light on a registered (filled) day, rose elsewhere.
    val ovulationTint = if (onTile || mark == DayMark.Registered) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.ovulationDot
    Box(
        modifier = Modifier
            .fillMaxSize()
            // The whole column is the button, but the press only shows on the circle.
            .then(
                if (interactive) {
                    Modifier.combinedClickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { onClick?.invoke() },
                        onLongClick = onLongClick,
                    )
                } else {
                    Modifier
                },
            )
            .clearAndSetSemantics {
                testTag = dayTestTag(date)
                contentDescription = description
                if (onClick != null) {
                    role = Role.Button
                    onClick { onClick(); true }
                }
                if (onLongClick != null) onLongClick(label = detailLabel) { onLongClick(); true }
                if (isSelected != null) selected = isSelected
            },
        contentAlignment = Alignment.TopCenter,
    ) {
        // The circle has a fixed size, so its number grows only up to a cap.
        CappedFontScale(DAY_CELL_MAX_FONT_SCALE) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(DAY_CIRCLE_SIZE)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .then(if (isFertile && mark == null && !onTile) Modifier.background(fertileBackground, CircleShape) else Modifier)
                    .then(if (onTile) Modifier else Modifier.dayMark(mark, primary, MaterialTheme.colorScheme.primaryContainer))
                    // In the week strip the sliding tile drawn by WeekStrip is the feedback, so there is no ripple on top of it.
                    .then(if (isSelected == null) Modifier.indication(interactionSource, ripple()) else Modifier),
            ) {
                Text(
                    text = date.dayOfMonth.toString(),
                    color = textColor,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isToday) FontWeight.Bold else null,
                )
                // Decorative: the cell's description already says "ovulación".
                if (isOvulation) {
                    Icon(
                        painterResource(R.drawable.ic_day_ovulation),
                        contentDescription = null,
                        tint = ovulationTint,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp).size(OVULATION_ICON_SIZE),
                    )
                }
            }
        }
        Box(Modifier.align(Alignment.BottomCenter)) { underDay() }
    }
}

/** Day cells grow their text up to this scale; above it the number would no longer fit the circle. */
private const val DAY_CELL_MAX_FONT_SCALE = 1.3f

/** Day-number colour per phase (PHASE_COLORS §1); menstrual days keep their own mark. Each one passes 4.5:1 as text. */
@Composable
private fun phaseColor(phase: CyclePhase): Color = when (phase) {
    CyclePhase.Follicular -> MaterialTheme.colorScheme.onSecondaryContainer
    CyclePhase.Ovulation -> MaterialTheme.colorScheme.tertiary
    CyclePhase.Luteal -> Plum
    CyclePhase.Menstrual -> Color.Unspecified
}

@Composable
private fun Dot(color: Color) {
    Box(modifier = Modifier.size(6.dp).background(color, CircleShape))
}

@Composable
private fun LegendIcon(@DrawableRes icon: Int, tint: Color) {
    Box(modifier = Modifier.size(18.dp), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
    }
}

private fun Modifier.dayMark(mark: DayMark?, primary: Color, primaryContainer: Color): Modifier = when (mark) {
    DayMark.Registered -> background(primary, CircleShape)
    DayMark.Upcoming -> background(primaryContainer, CircleShape).dashedCircle(primary, 1.5.dp)
    DayMark.Estimated -> dashedCircle(primary, 1.5.dp)
    null -> this
}

/**
 * calendar-redesign: the legend as one short line of samples; [onClick] opens the full legend.
 * With [ovulationHidden] the calendar has no fertile or ovulation days, so their samples go too.
 */
@Composable
fun CalendarLegendLine(onClick: () -> Unit, modifier: Modifier = Modifier, ovulationHidden: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(R.string.calendar_legend_action)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClickLabel = label, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
                onClick { onClick(); true }
            }
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 4.dp, vertical = 6.dp),
    ) {
        LegendSample(stringResource(R.string.calendar_legend_short_period)) { Box(Modifier.size(8.dp).background(colors.primary, CircleShape)) }
        LegendSample(stringResource(R.string.calendar_legend_short_estimated)) { Box(Modifier.size(10.dp).dashedCircle(colors.primary, 1.5.dp)) }
        if (!ovulationHidden) {
            LegendSample(stringResource(R.string.calendar_legend_short_fertile)) { Box(Modifier.size(8.dp).background(colors.tertiaryContainer, CircleShape).border(1.dp, colors.tertiary, CircleShape)) }
            LegendSample(stringResource(R.string.calendar_legend_short_ovulation)) { Icon(painterResource(R.drawable.ic_day_ovulation), null, tint = colors.ovulationDot, modifier = Modifier.size(10.dp)) }
        }
        if (!LocalHideSexualContent.current) {
            LegendSample(stringResource(R.string.calendar_legend_sex)) { Icon(painterResource(R.drawable.ic_day_sex), null, tint = colors.loggedDot, modifier = Modifier.size(10.dp)) }
        }
        LegendSample(stringResource(R.string.calendar_legend_short_logs)) { Box(Modifier.size(5.dp).background(colors.secondary, CircleShape)) }
    }
}

@Composable
private fun LegendSample(text: String, sample: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        sample()
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

/** Legend for the marks the calendar can show; with [ovulationHidden], why the phases and the ovulation are missing. */
@Composable
fun CalendarLegend(
    modifier: Modifier = Modifier,
    showEstimated: Boolean = true,
    contraceptionMarks: Collection<ContraceptionMark> = emptyList(),
    logs: Collection<DailyLog> = emptyList(),
    ovulationHidden: Boolean = false,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LegendRow(mark = DayMark.Registered, label = stringResource(R.string.calendar_legend_registered))
        LegendRow(mark = DayMark.Upcoming, label = stringResource(R.string.calendar_legend_upcoming))
        if (showEstimated) {
            LegendRow(mark = DayMark.Estimated, label = stringResource(R.string.calendar_legend_estimated))
            if (!ovulationHidden) {
                PhaseLegendRow(CyclePhase.Follicular, stringResource(R.string.calendar_legend_follicular))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LegendIcon(R.drawable.ic_day_ovulation, MaterialTheme.colorScheme.ovulationDot)
                    Text(text = stringResource(R.string.calendar_legend_ovulation), style = MaterialTheme.typography.bodyMedium)
                }
                PhaseLegendRow(CyclePhase.Luteal, stringResource(R.string.calendar_legend_luteal))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.size(18.dp).background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape))
                    Text(text = stringResource(R.string.calendar_legend_fertile), style = MaterialTheme.typography.bodyMedium)
                }
            }
            // Only the symbols this calendar shows; there is no heart while sexual content is hidden.
            val hideSexualContent = LocalHideSexualContent.current
            val symbols = remember(logs, hideSexualContent) { logs.mapNotNullTo(mutableSetOf()) { it.daySymbol(hideSexualContent) } }
            if (DaySymbol.Heart in symbols) SymbolLegendRow(DaySymbol.Heart, stringResource(R.string.calendar_legend_sex))
            if (DaySymbol.Dot in symbols) SymbolLegendRow(DaySymbol.Dot, stringResource(R.string.calendar_legend_logs))
            // contraception-calendar: only the marks this calendar has.
            contraceptionMarks.firstOrNull { it is ContraceptionMark.Due }?.let { ContraceptionLegendRow(it, R.string.calendar_legend_contraception_due) }
            contraceptionMarks.firstOrNull { it is ContraceptionMark.Overdue }?.let { ContraceptionLegendRow(it, R.string.calendar_legend_contraception_overdue) }
            contraceptionMarks.firstOrNull { it is ContraceptionMark.Done }?.let { ContraceptionLegendRow(it, R.string.contraception_mark_done) }
            if (ovulationHidden) {
                Text(
                    text = stringResource(R.string.contraception_ovulation_hidden),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun SymbolLegendRow(symbol: DaySymbol, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.size(18.dp), contentAlignment = Alignment.Center) { DaySymbolMark(symbol) }
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ContraceptionLegendRow(mark: ContraceptionMark, @StringRes label: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LegendIcon(mark.iconRes(), mark.tint())
        Text(text = stringResource(label), style = MaterialTheme.typography.bodyMedium)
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

private val OVULATION_ICON_SIZE = 9.dp

/** A day of the week strip or the month: its circle, and the column with the discs under it. */
private val DAY_CIRCLE_SIZE = 36.dp
private val DAY_HEIGHT = DAY_CIRCLE_SIZE + 4.dp + LOG_DISC_SIZE

/** Ovulation and daily-log icons share the brand rose, readable on the fertile background; their shapes tell them apart. */
internal val ColorScheme.ovulationDot: Color get() = primary
internal val ColorScheme.loggedDot: Color get() = primary
