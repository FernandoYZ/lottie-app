package com.fernandoyz.lottie.presentation.home

import androidx.compose.ui.res.painterResource
import com.fernandoyz.lottie.presentation.calendar.shortLabelRes
import androidx.compose.ui.res.stringArrayResource
import com.fernandoyz.lottie.presentation.common.rememberLogBadges
import com.fernandoyz.lottie.presentation.common.LevelScale
import com.fernandoyz.lottie.presentation.common.formatCompactDate
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.heightIn
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import java.util.Locale
import java.time.format.DateTimeFormatter
import androidx.compose.animation.core.tween
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import com.fernandoyz.lottie.presentation.common.LottieCard
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.semantics.text
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.fernandoyz.lottie.presentation.common.CappedFontScale
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.ui.theme.Plum
import com.fernandoyz.lottie.ui.theme.PlumPastel
import com.fernandoyz.lottie.presentation.common.UndoSnackbar
import com.fernandoyz.lottie.domain.CycleRing
import com.fernandoyz.lottie.domain.HomeAction
import com.fernandoyz.lottie.domain.HomeHeadline
import com.fernandoyz.lottie.domain.CyclePhase
import com.fernandoyz.lottie.domain.PregnancyChance
import com.fernandoyz.lottie.domain.HomeStatus
import com.fernandoyz.lottie.presentation.calendar.nameRes
import com.fernandoyz.lottie.presentation.calendar.labelRes
import com.fernandoyz.lottie.presentation.common.Tag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.fernandoyz.lottie.domain.PeriodEstimate
import com.fernandoyz.lottie.domain.RingKind
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import com.fernandoyz.lottie.presentation.calendar.DayDetailSheet
import com.fernandoyz.lottie.presentation.common.WeekStrip
import com.fernandoyz.lottie.presentation.common.formatShortDate
import com.fernandoyz.lottie.presentation.history.HistoryUiState
import com.fernandoyz.lottie.presentation.history.HistoryViewModel
import com.fernandoyz.lottie.presentation.history.messageRes
import com.fernandoyz.lottie.ui.theme.LottieTheme
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.cos
import kotlin.math.sin

/** Stateful container: connects [HistoryViewModel] with the stateless [HomeScreen]. */
@Composable
fun HomeRoute(
    viewModel: HistoryViewModel,
    onOpenDailyLog: (LocalDate) -> Unit,
    onEditMenstruations: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    HomeScreen(
        uiState = uiState,
        onRetry = viewModel::retry,
        onMainAction = viewModel::onMainActionTapped,
        onOpenDailyLog = { onOpenDailyLog(uiState.today) },
        onEditMenstruations = onEditMenstruations,
        onDayTapped = viewModel::onDayTapped,
        onDayFocused = viewModel::onDayFocused,
        onFocusToday = viewModel::onFocusToday,
        onTodayMood = viewModel::onTodayMood,
        quickActions = HomeQuickActions(viewModel::onSexToggled, viewModel::onSymptomToggled, viewModel::onContraceptionToggled),
        onDismissDayDetail = viewModel::onDismissDayDetail,
        onDelayToTomorrow = viewModel::onDelayToTomorrow,
        onUndo = viewModel::onUndo,
        onUndoDismissed = viewModel::onUndoDismissed,
        onOpenDailyLogFor = { date ->
            viewModel.onDismissDayDetail()
            onOpenDailyLog(date)
        },
        modifier = modifier,
    )
}

/** Home tab: week, cycle ring, cycle day, main action and next dates (HOME §2-§5, §7). */
@Composable
fun HomeScreen(
    uiState: HistoryUiState,
    onRetry: () -> Unit,
    onMainAction: () -> Unit,
    onOpenDailyLog: () -> Unit,
    modifier: Modifier = Modifier,
    onEditMenstruations: () -> Unit = {},
    onDayTapped: (LocalDate) -> Unit = {},
    onDismissDayDetail: () -> Unit = {},
    onOpenDailyLogFor: (LocalDate) -> Unit = {},
    onDelayToTomorrow: () -> Unit = {},
    onUndo: () -> Unit = {},
    onUndoDismissed: () -> Unit = {},
    onDayFocused: (LocalDate) -> Unit = {},
    onFocusToday: () -> Unit = {},
    onTodayMood: (Int) -> Unit = {},
    quickActions: HomeQuickActions = HomeQuickActions(),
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

        else -> Box(modifier.fillMaxSize()) {
            HomeContent(uiState, onMainAction, onOpenDailyLog, onEditMenstruations, onDayTapped, onDelayToTomorrow, onDayFocused, onFocusToday, onOpenDailyLogFor, onTodayMood, quickActions)
            // "Empezó/Terminó mi menstruación" can be undone (undo-snackbars S1).
            UndoSnackbar(uiState.undo, onUndo, onUndoDismissed, Modifier.align(Alignment.BottomCenter))
        }
    }

    uiState.selectedDay?.let { date ->
        DayDetailSheet(
            date = date,
            mark = uiState.marksFor(YearMonth.from(date))[date],
            info = uiState.selectedDayInfo,
            log = uiState.selectedDayLog,
            onOpenDailyLog = if (date.isAfter(uiState.today)) null else { { onOpenDailyLogFor(date) } },
            onDismiss = onDismissDayDetail,
        )
    }

}

@Composable
private fun HomeContent(
    uiState: HistoryUiState,
    onMainAction: () -> Unit,
    onOpenDailyLog: () -> Unit,
    onEditMenstruations: () -> Unit,
    onDayTapped: (LocalDate) -> Unit,
    onDelayToTomorrow: () -> Unit,
    onDayFocused: (LocalDate) -> Unit,
    onFocusToday: () -> Unit,
    onOpenDailyLogFor: (LocalDate) -> Unit,
    onTodayMood: (Int) -> Unit,
    quickActions: HomeQuickActions,
    modifier: Modifier = Modifier,
) {
    val status = uiState.homeStatus
    // home-day-focus: ring, centre and chips follow the focused week day; buttons and the card stay on today.
    val focus = uiState.focusStatus
    val focusedDay = uiState.focusedDay
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        WeekStrip(
            days = uiState.week,
            today = uiState.today,
            marksFor = uiState::marksFor,
            onDayClick = onDayFocused,
            selectedDay = focusedDay,
            onDayLongClick = onDayTapped,
            ovulationDaysFor = uiState::ovulationDaysFor,
            fertileDaysFor = uiState::fertileDaysFor,
            logBadges = rememberLogBadges(uiState.logs),
            phasesFor = uiState::phasesFor,
            modifier = Modifier.fillMaxWidth(),
        )

        // home-stable-header: the date line is always there with the same height ("Hoy · martes 1 dic", or the
        // focused day with "Volver a hoy"), so choosing a day never pushes the ring down.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().heightIn(min = DATE_LINE_HEIGHT),
        ) {
            Crossfade(targetState = focusedDay, animationSpec = tween(FOCUS_FADE_MS), label = "date line", modifier = Modifier.weight(1f)) { day ->
                // One line always, shrinking a little only when it does not fit, so the line never grows.
                val style = MaterialTheme.typography.titleMedium
                BasicText(
                    text = day?.let(::formatWeekdayDate) ?: stringResource(R.string.home_today_date, formatWeekdayDate(uiState.today)),
                    style = style.copy(color = MaterialTheme.colorScheme.onSurface),
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = DATE_LINE_MIN_FONT, maxFontSize = style.fontSize),
                )
            }
            // Always laid out, only faded: with a large font the button is taller than the bare text line.
            val backAlpha by animateFloatAsState(if (focusedDay != null) 1f else 0f, tween(FOCUS_FADE_MS), label = "back to today")
            TextButton(
                onClick = onFocusToday,
                enabled = focusedDay != null,
                modifier = Modifier
                    .alpha(backAlpha)
                    .then(if (focusedDay == null) Modifier.clearAndSetSemantics {} else Modifier),
            ) { Text(stringResource(R.string.home_focus_back_to_today)) }
        }

        Box(modifier = Modifier.size(240.dp).testTag(HOME_RING_TAG), contentAlignment = Alignment.Center) {
            focus.ring?.let { CycleRingCanvas(it, Modifier.fillMaxSize()) }
            // The center must fit inside the ring's inner circle, also with a large system font.
            Crossfade(targetState = focus.headline, animationSpec = tween(FOCUS_FADE_MS), label = "ring centre") { headline ->
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CappedFontScale(RING_MAX_FONT_SCALE) { RingCenter(headline) }
                }
            }
        }

        CycleTags(focus)

        // home-actions S2: the buttons act on today or on the focused past day; a future day has none.
        if (!uiState.actionDay.isAfter(uiState.today)) {
            DayActions(uiState, onMainAction, { onOpenDailyLogFor(uiState.actionDay) }, onEditMenstruations, onDelayToTomorrow, onTodayMood, quickActions)
        }

        uiState.estimate?.let { NextDatesCard(it, status, uiState.today) }

    }
}


private val RING_LABEL_WIDTH = 170.dp

/** Above this scale the big number and its two-line label would reach the ring track (inner circle about 192 dp). */
private const val RING_MAX_FONT_SCALE = 1.2f

/** home-ring: a number headline shows the number big with a short label; screen readers hear the whole sentence. */
@Composable
private fun RingCenter(headline: HomeHeadline) {
    val sentence = headlineText(headline)
    val number: Pair<Int, String>? = when (headline) {
        is HomeHeadline.PeriodIn -> headline.days to pluralStringResource(R.plurals.home_ring_period_in_label, headline.days)
        is HomeHeadline.OvulationIn -> headline.days to pluralStringResource(R.plurals.home_ring_ovulation_in_label, headline.days)
        is HomeHeadline.Delay -> headline.days to pluralStringResource(R.plurals.home_ring_delay_label, headline.days)
        is HomeHeadline.MenstruationDay -> headline.day to stringResource(R.string.home_ring_menstruation_day_label)
        else -> null
    }
    if (number == null) {
        Text(text = sentence, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.padding(40.dp))
        return
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        // Stays inside the ring, also with a large font.
        modifier = Modifier.width(RING_LABEL_WIDTH).semantics(mergeDescendants = true) { contentDescription = sentence },
    ) {
        Text(text = number.first.toString(), style = MaterialTheme.typography.displayLarge)
        Text(
            text = number.second,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** home-ux: "Día 12 de 28 · Folicular · Embarazo: alta" as one line of text; chips were too heavy for Home. */
@Composable
private fun CycleTags(status: HomeStatus) {
    val day = status.cycleDay ?: return
    val dayText = status.cycleLengthDays?.let { stringResource(R.string.home_cycle_day_of_short, day, it) } ?: stringResource(R.string.day_detail_cycle_day_short, day)
    // "3 · día de menstruación" in the ring already says it.
    val phase = status.phase?.takeIf { !(it == CyclePhase.Menstrual && status.headline is HomeHeadline.MenstruationDay) }
    val phaseText = phase?.let { stringResource(it.nameRes()) }
    // pregnancy-chance: what "fértil" means for the user; the explanation is behind ⓘ.
    val chance = status.pregnancyChance
    val chanceText = chance?.let { stringResource(it.shortLabelRes()) }
    // Screen readers (and tests) still get the cycle as one line, read in order.
    val spoken = listOfNotNull(dayText, phaseText, chanceText).joinToString(" · ") { it.replace(' ', NO_BREAK_SPACE) }
    val colors = MaterialTheme.colorScheme

    // ring-tags: one pill per fact, tinted like the ring, so the line reads at a glance.
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { text = AnnotatedString(spoken) },
    ) {
        CyclePill(dayText, colors.surfaceContainerLowest, colors.onSurface, border = colors.outlineVariant) {
            Icon(painterResource(R.drawable.ic_solar_calendar_linear), contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
        }
        if (phase != null && phaseText != null) {
            val (container, accent) = phase.pillColors()
            CyclePill(phaseText, container, colors.onSurface) {
                Box(modifier = Modifier.size(10.dp).background(accent, CircleShape))
            }
        }
        if (chance != null && chanceText != null) {
            CyclePill(chanceText, colors.tertiaryContainer, colors.onTertiaryContainer) { ChanceDots(chance, colors.tertiary) }
        }
    }
}

/** A rounded pill with a small leading mark and its text. */
@Composable
private fun CyclePill(text: String, container: Color, content: Color, border: Color? = null, leading: @Composable () -> Unit) {
    Surface(
        shape = CircleShape,
        color = container,
        border = border?.let { BorderStroke(1.dp, it) },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        ) {
            leading()
            Text(text, style = MaterialTheme.typography.labelLarge, color = content)
        }
    }
}

/** pregnancy-chance in three steps: 1, 2 or 3 filled dots, so the level does not rely on colour alone. */
@Composable
private fun ChanceDots(chance: PregnancyChance, color: Color) {
    val filled = chance.ordinal + 1
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(3) { index ->
            Box(modifier = Modifier.size(6.dp).background(if (index < filled) color else color.copy(alpha = 0.25f), CircleShape))
        }
    }
}

/** The pill's background and its dot, matching the phase colours of the ring and the calendar. */
@Composable
private fun CyclePhase.pillColors(): Pair<Color, Color> {
    val colors = MaterialTheme.colorScheme
    return when (this) {
        CyclePhase.Menstrual -> colors.primaryContainer to colors.primary
        CyclePhase.Follicular -> colors.secondaryContainer to colors.secondary
        CyclePhase.Ovulation -> colors.tertiaryContainer to colors.tertiary
        CyclePhase.Luteal -> PlumPastel to Plum
    }
}

@Composable
private fun headlineText(headline: HomeHeadline): String = when (headline) {
    HomeHeadline.NoRecords -> stringResource(R.string.home_headline_no_records)
    is HomeHeadline.MenstruationDay -> stringResource(R.string.home_headline_menstruation_day, headline.day)
    is HomeHeadline.Delay -> pluralStringResource(R.plurals.home_headline_delay, headline.days, headline.days)
    HomeHeadline.PeriodToday -> stringResource(R.string.home_headline_period_today)
    HomeHeadline.OvulationToday -> stringResource(R.string.home_headline_ovulation_today)
    is HomeHeadline.OvulationIn -> pluralStringResource(R.plurals.home_headline_ovulation_in, headline.days, headline.days)
    is HomeHeadline.PeriodIn -> pluralStringResource(R.plurals.home_headline_period_in, headline.days, headline.days)
    HomeHeadline.OvulationDay -> stringResource(R.string.home_headline_ovulation_day)
    HomeHeadline.NoData -> stringResource(R.string.home_headline_no_data)
}

/** One arc per phase, starting at the top and going clockwise; a dot marks today (HOME §3). */
@Composable
private fun CycleRingCanvas(ring: CycleRing, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val kindColor: (RingKind) -> Color = { kind ->
        when (kind) {
            RingKind.Menstrual -> colors.primary
            RingKind.Fertile -> colors.tertiary
            RingKind.Follicular -> colors.secondary
            RingKind.Luteal -> Plum
            RingKind.Other -> colors.surfaceVariant
        }
    }
    val delayColor = colors.outline
    val markerFill = colors.surfaceContainerLowest
    val markerRing = colors.primary
    val textMeasurer = rememberTextMeasurer()
    val markerTextStyle = MaterialTheme.typography.labelSmall.copy(color = colors.primary, fontWeight = FontWeight.Bold)

    // ring-design: on first show the ring draws itself clockwise from the top, and the marker travels
    // with it to its day. Later, the marker travels to the focused day (and back to today) instead of
    // jumping. Compose finishes both at once when the system turns animations off.
    val drawn = remember { Animatable(0f) }
    LaunchedEffect(Unit) { drawn.animateTo(1f, tween(RING_DRAW_MS, easing = FastOutSlowInEasing)) }
    val markerTarget = (ring.todayIndex + 0.5f) / ring.lengthDays
    val markerFraction = remember { Animatable(0f) }
    LaunchedEffect(markerTarget) {
        markerFraction.animateTo(markerTarget, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow))
    }

    Canvas(modifier = modifier) {
        val strokeWidth = 18.dp.toPx()
        // Same geometry as before: the track keeps its place and the marker reaches 2 dp past its inner edge.
        val markerRadius = strokeWidth / 2 + 2.dp.toPx()
        val inset = strokeWidth / 2 + 4.dp.toPx()
        val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
        val topLeft = Offset(inset, inset)
        val radius = arcSize.width / 2
        val degreesPerDay = 360f / ring.lengthDays
        val visibleEnd = drawn.value * 360f

        // The sweep gradient starts at 3 o'clock: turn the canvas so 0° is the top of the ring.
        rotate(-90f) {
            if (ring.delayed) {
                drawArc(delayColor, 0f, visibleEnd, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(strokeWidth))
                return@rotate
            }
            // Round ends reach half the stroke past the arc, so each arc is shortened by that angle on both sides.
            val capDegrees = Math.toDegrees((strokeWidth / 2 / radius).toDouble()).toFloat()
            val gap = if (ring.segments.size > 1) RING_GAP_DEGREES + capDegrees * 2 else 0f
            ring.segments.forEach { segment ->
                val start = segment.firstDay * degreesPerDay + gap / 2
                val fullSweep = (segment.days * degreesPerDay - gap).coerceAtLeast(MIN_SWEEP_DEGREES)
                val sweep = minOf(fullSweep, visibleEnd - start)
                if (sweep <= 0f) return@forEach
                val base = kindColor(segment.kind)
                // Each phase fades from its colour to a lighter shade, clockwise.
                val brush = Brush.sweepGradient(
                    0f to base,
                    (start / 360f) to base,
                    ((start + fullSweep) / 360f).coerceAtMost(1f) to lerp(base, Color.White, PHASE_FADE),
                    1f to lerp(base, Color.White, PHASE_FADE),
                    center = center,
                )
                drawArc(brush, start, sweep, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(strokeWidth, cap = StrokeCap.Round))
            }
        }
        if (ring.delayed) return@Canvas

        // The marker: a white disc with a rose rim, a soft shadow and the cycle day inside.
        val angle = Math.toRadians((-90f + markerFraction.value * 360f).toDouble())
        val marker = Offset(center.x + radius * cos(angle).toFloat(), center.y + radius * sin(angle).toFloat())
        val markerAlpha = drawn.value
        drawCircle(Color.Black.copy(alpha = 0.12f * markerAlpha), radius = markerRadius + 0.5.dp.toPx(), center = marker + Offset(0f, 1.dp.toPx()))
        drawCircle(markerFill.copy(alpha = markerAlpha), radius = markerRadius, center = marker)
        drawCircle(markerRing.copy(alpha = markerAlpha), radius = markerRadius - 1.dp.toPx(), center = marker, style = Stroke(2.dp.toPx()))
        // A fixed size, whatever the system font: the number must fit the disc. The centre already says the day.
        val label = textMeasurer.measure(
            (ring.todayIndex + 1).toString(),
            markerTextStyle.copy(fontSize = (MARKER_TEXT_SP / fontScale).sp),
        )
        drawText(
            label,
            topLeft = marker - Offset(label.size.width / 2f, label.size.height / 2f),
            alpha = markerAlpha,
        )
    }
}

private const val RING_DRAW_MS = 700
private const val RING_GAP_DEGREES = 2f
private const val MIN_SWEEP_DEGREES = 0.5f
private const val PHASE_FADE = 0.35f
private const val MARKER_TEXT_SP = 10f

@Composable
private fun NextDatesCard(estimate: PeriodEstimate, status: HomeStatus, today: LocalDate) {
    var showInfo by rememberSaveable { mutableStateOf(false) }
    // home-ux: short dates ("12 dic"; the year only when it is not this one) and "en N días".
    val start = formatCompactDate(estimate.start, today)
    val days = status.daysToNextPeriod
    LottieCard(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp)) {
            Column(
                modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = when {
                        // The ring already counts the days to the period (home-ring).
                        estimate.isPast || days == null || days < 0 || status.headline is HomeHeadline.PeriodIn ->
                            stringResource(R.string.home_next_period, start)
                        days == 0 -> stringResource(R.string.home_next_period_today, start)
                        else -> pluralStringResource(R.plurals.home_next_period_in, days, start, days)
                    },
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (estimate.isPast) {
                    Text(text = stringResource(R.string.estimate_past), style = MaterialTheme.typography.bodyMedium)
                }
                status.nextFertileWindow?.let { (fertileStart, fertileEnd) ->
                    Text(
                        text = stringResource(R.string.home_fertile_window, formatCompactRange(fertileStart, fertileEnd, today)),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
            // The approximate note (HOME §7.4) and the disclaimer live behind ⓘ (home-less-text).
            IconButton(onClick = { showInfo = true }) {
                Icon(painterResource(R.drawable.ic_solar_info_circle_linear), contentDescription = stringResource(R.string.home_estimate_info_action))
            }
        }
    }
    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (estimate.isApproximate) Text(stringResource(R.string.estimate_approximate))
                    // contraception S4: no chance is shown, so its explanation gives way to why.
                    if (estimate.ovulationEstimated) {
                        Text(stringResource(R.string.pregnancy_chance_info))
                    } else {
                        Text(stringResource(R.string.contraception_ovulation_hidden))
                    }
                    Text(stringResource(R.string.estimate_disclaimer))
                }
            },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text(stringResource(R.string.action_close)) } },
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    LottieTheme {
        HomeScreen(
            uiState = HistoryUiState(
                today = LocalDate.of(2026, 6, 11),
                isLoading = false,
                records = listOf(MenstruationRecord(1, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 4))),
                estimate = PeriodEstimate(LocalDate.of(2026, 6, 29), LocalDate.of(2026, 7, 2), isPast = false, isApproximate = true),
            ),
            onRetry = {},
            onMainAction = {},
            onOpenDailyLog = {},
        )
    }
}

/** "¿Retraso?" (PREDICTIONS §5.1): moves the estimated start to tomorrow, or opens the calendar to register it. */
@Composable
internal fun DelayButton(enabled: Boolean, onDelayToTomorrow: () -> Unit, onEditMenstruations: () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { open = true }, enabled = enabled) { Text(stringResource(R.string.home_delay)) }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            text = { Text(stringResource(R.string.home_delay_body)) },
            confirmButton = {
                TextButton(onClick = { open = false; onDelayToTomorrow() }) { Text(stringResource(R.string.home_delay_move)) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { open = false }) { Text(stringResource(R.string.action_cancel)) }
                    TextButton(onClick = { open = false; onEditMenstruations() }) { Text(stringResource(R.string.home_delay_register)) }
                }
            },
        )
    }
}

/** home-day-focus: "Jueves 4 dic" above the ring when Home shows another day. */
private fun formatWeekdayDate(date: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern("EEEE d MMM", Locale.forLanguageTag("es"))).replaceFirstChar { it.uppercase() }.removeSuffix(".")

private const val FOCUS_FADE_MS = 200

/** Tag of the cycle ring, for tests. */
const val HOME_RING_TAG = "home_ring"

/** Tall enough for "Volver a hoy", so the line keeps its height with or without it. */
private val DATE_LINE_HEIGHT = 48.dp
private val DATE_LINE_MIN_FONT = 12.sp

/** home-ux: "10–15 jun" in one month, "28 jun – 2 jul" across two; the year only when it is not this one. */
private fun formatCompactRange(start: LocalDate, end: LocalDate, today: LocalDate): String =
    if (start.year == end.year && start.month == end.month) {
        "${start.dayOfMonth}–${formatCompactDate(end, today)}"
    } else {
        "${formatCompactDate(start, today)} – ${formatCompactDate(end, today)}"
    }
private const val NO_BREAK_SPACE = ' '
