package com.fernandoyz.lottie.presentation.home

import com.fernandoyz.lottie.presentation.common.LottieAlertDialog
import com.fernandoyz.lottie.presentation.common.LocalNavBarSpace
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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.onClick
import com.fernandoyz.lottie.domain.RingSegment
import com.fernandoyz.lottie.ui.theme.RingRose
import com.fernandoyz.lottie.ui.theme.RingDustyRose
import com.fernandoyz.lottie.ui.theme.RingSage
import com.fernandoyz.lottie.ui.theme.RingPlum
import com.fernandoyz.lottie.ui.theme.OnPlumPastel
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.res.ResourcesCompat
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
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
            UndoSnackbar(uiState.undo, onUndo, onUndoDismissed, Modifier.align(Alignment.BottomCenter).padding(bottom = LocalNavBarSpace.current))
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
            .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 24.dp + LocalNavBarSpace.current),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // home-stable-header: "Hoy" big on the left and the date on the right, or the focused day with
        // "Volver a hoy", always the same height, so choosing a day never pushes the ring down.
        // Screen readers (and tests) hear it as one line: "Hoy · Domingo 13 dic".
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().heightIn(min = DATE_LINE_HEIGHT),
        ) {
            val sentence = focusedDay?.let(::formatWeekdayDate) ?: stringResource(R.string.home_today_date, formatWeekdayDate(uiState.today))
            Crossfade(
                targetState = focusedDay,
                animationSpec = tween(FOCUS_FADE_MS),
                label = "date line",
                modifier = Modifier.weight(1f).clearAndSetSemantics { text = AnnotatedString(sentence) },
            ) { day ->
                // One line always, shrinking a little only when it does not fit, so the line never grows.
                val style = MaterialTheme.typography.headlineLarge
                BasicText(
                    text = day?.let(::formatWeekdayDate) ?: stringResource(R.string.home_today_title),
                    style = style.copy(color = MaterialTheme.colorScheme.onSurface),
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = DATE_LINE_MIN_FONT, maxFontSize = style.fontSize),
                )
            }
            // Both always laid out, only faded: the line keeps its height and width either way.
            val backAlpha by animateFloatAsState(if (focusedDay != null) 1f else 0f, tween(FOCUS_FADE_MS), label = "back to today")
            Box(contentAlignment = Alignment.CenterEnd) {
                Text(
                    text = formatCompactDate(uiState.today, uiState.today),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.alpha(1f - backAlpha).clearAndSetSemantics {},
                )
                // A plain rose link, "Hoy ›", where the date was; spoken as "Volver a hoy".
                val backLabel = stringResource(R.string.home_focus_back_to_today)
                TextButton(
                    onClick = onFocusToday,
                    enabled = focusedDay != null,
                    modifier = Modifier
                        .alpha(backAlpha)
                        .clearAndSetSemantics {
                            if (focusedDay != null) {
                                text = AnnotatedString(backLabel)
                                role = Role.Button
                                onClick { onFocusToday(); true }
                            }
                        },
                ) {
                    Text(
                        stringResource(R.string.home_focus_back_link),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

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

        // The ring carries the cycle as one line for screen readers: "Día 12 de 28 · Folicular · Embarazo: baja".
        val line = cycleLine(focus)
        // ring-pastel: the phase tapped on the ring; choosing another day clears it.
        var picked by remember(focusedDay) { mutableStateOf<RingKind?>(null) }
        Box(
            modifier = Modifier
                .size(RING_BOX)
                .testTag(HOME_RING_TAG)
                .semantics { line?.let { text = AnnotatedString(it) } },
            contentAlignment = Alignment.Center,
        ) {
            focus.ring?.let { ring -> CycleRingCanvas(ring, picked, { kind -> picked = kind }, Modifier.fillMaxSize()) }
            // The center must fit inside the ring's inner circle, also with a large system font.
            Crossfade(targetState = focus.headline to focus.pregnancyChance, animationSpec = tween(FOCUS_FADE_MS), label = "ring centre") { (headline, chance) ->
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CappedFontScale(RING_MAX_FONT_SCALE) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            RingCenter(headline)
                            RingPhase(focus)
                            chance?.let { ChanceChip(it) }
                        }
                    }
                }
            }
        }

        // home-actions S2: the buttons act on today or on the focused past day; a future day has none.
        if (!uiState.actionDay.isAfter(uiState.today)) {
            DayActions(uiState, onMainAction, { onOpenDailyLogFor(uiState.actionDay) }, onEditMenstruations, onDelayToTomorrow, onTodayMood, quickActions)
        }

        val pickedKind = picked
        val pickedSegment = pickedKind?.let { kind -> focus.ring?.segments?.firstOrNull { it.kind == kind } }
        if (pickedKind != null && pickedSegment != null) {
            PhaseCard(pickedKind, pickedSegment)
        } else {
            uiState.estimate?.let { NextDatesCard(it, status, uiState.today) }
        }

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

/**
 * ring-pastel: the marker's phase under the centre, named like the ring ("Fértil" in the fertile window)
 * and in its dark tone, so the phase never relies on colour. Screen readers hear it in the ring's line.
 */
@Composable
private fun RingPhase(status: HomeStatus) {
    val ring = status.ring ?: return
    if (ring.delayed) return
    val kind = ring.kindAt(ring.todayIndex)
    // "día de menstruación" in the centre already says it.
    if (kind == RingKind.Other || (kind == RingKind.Menstrual && status.headline is HomeHeadline.MenstruationDay)) return
    val name = when (kind) {
        RingKind.Menstrual -> R.string.home_ring_label_menstrual
        RingKind.Follicular -> R.string.home_ring_label_follicular
        RingKind.Fertile -> R.string.home_ring_label_fertile
        RingKind.Luteal, RingKind.Other -> R.string.home_ring_label_luteal
    }
    val tone = ringKindLabel(kind)
    Text(stringResource(name), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = tone, modifier = Modifier.clearAndSetSemantics {})
}

/** "Día 12 de 28 · Folicular · Embarazo: alta": the cycle as one line, for screen readers; null without cycle data. */
@Composable
private fun cycleLine(status: HomeStatus): String? {
    val day = status.cycleDay ?: return null
    val dayText = status.cycleLengthDays?.let { stringResource(R.string.home_cycle_day_of_short, day, it) } ?: stringResource(R.string.day_detail_cycle_day_short, day)
    // "3 · día de menstruación" in the ring already says it.
    val phase = status.phase?.takeIf { !(it == CyclePhase.Menstrual && status.headline is HomeHeadline.MenstruationDay) }
    val phaseText = phase?.let { stringResource(it.nameRes()) }
    val chanceText = status.pregnancyChance?.let { stringResource(it.shortLabelRes()) }
    return listOfNotNull(dayText, phaseText, chanceText).joinToString(" · ") { it.replace(' ', NO_BREAK_SPACE) }
}

/** pregnancy-chance inside the ring: dots and "Embarazo: alta"; teal only when high. The ring's line already says it. */
@Composable
private fun ChanceChip(chance: PregnancyChance) {
    val colors = MaterialTheme.colorScheme
    val high = chance == PregnancyChance.High
    Surface(
        shape = CircleShape,
        color = if (high) colors.tertiaryContainer else colors.surfaceContainerLowest,
        contentColor = if (high) colors.onTertiaryContainer else colors.onSurface,
        modifier = Modifier.padding(top = 8.dp).clearAndSetSemantics {},
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            ChanceDots(chance, if (high) colors.tertiary else colors.onSurfaceVariant)
            Text(stringResource(chance.shortLabelRes()), style = MaterialTheme.typography.labelMedium)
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

/**
 * ring-pastel: one soft arc per phase with round ends; the only strong colour is the day marker, filled
 * with its phase's colour (HOME §3). Tapping an arc picks its phase: [onPick] gets it (null when tapped
 * again), its name shows outside the ring and the other arcs fade.
 */
@Composable
private fun CycleRingCanvas(ring: CycleRing, picked: RingKind?, onPick: (RingKind?) -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val labels = mapOf(
        RingKind.Menstrual to stringResource(R.string.home_ring_label_menstrual),
        RingKind.Follicular to stringResource(R.string.home_ring_label_follicular),
        RingKind.Fertile to stringResource(R.string.home_ring_label_fertile),
        RingKind.Luteal to stringResource(R.string.home_ring_label_luteal),
    )
    val markerTextStyle = MaterialTheme.typography.labelMedium.copy(color = Color.White, fontWeight = FontWeight.Bold)
    val markerColor = ringKindStrong(ring.kindAt(ring.todayIndex))
    val animatedMarker by animateColorAsState(markerColor, tween(FOCUS_FADE_MS), label = "marker colour")
    val delayColor = colors.surfaceDim
    val ringTone: (RingKind) -> Color = { kind ->
        when (kind) {
            RingKind.Menstrual -> RingRose
            RingKind.Follicular -> RingDustyRose
            RingKind.Fertile -> RingSage
            RingKind.Luteal -> RingPlum
            RingKind.Other -> colors.surfaceVariant
        }
    }
    val labelColor = picked?.let { ringKindLabel(it) } ?: Color.Transparent
    val textMeasurer = rememberTextMeasurer()
    val context = LocalContext.current
    val labelTypeface = remember { ResourcesCompat.getFont(context, R.font.nunito)?.let { Typeface.create(it, Typeface.BOLD) } }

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

    Canvas(
        modifier = modifier.pointerInput(ring, picked) {
            detectTapGestures { tap ->
                // Only taps on the track count; the centre stays free.
                val offset = tap - Offset(size.width / 2f, size.height / 2f)
                val mid = size.width / 2f - RING_LABEL_SPACE.toPx() - RING_THICKNESS.toPx() / 2
                if (ring.delayed || kotlin.math.abs(offset.getDistance() - mid) > RING_THICKNESS.toPx()) return@detectTapGestures
                val degrees = (Math.toDegrees(kotlin.math.atan2(offset.x, -offset.y).toDouble()).toFloat() + 360f) % 360f
                val kind = ring.kindAt((degrees / 360f * ring.lengthDays).toInt())
                onPick(if (kind == picked || kind == RingKind.Other) null else kind)
            }
        },
    ) {
        val thickness = RING_THICKNESS.toPx()
        val mid = size.minDimension / 2 - RING_LABEL_SPACE.toPx() - thickness / 2
        val arcSize = Size(mid * 2, mid * 2)
        val topLeft = Offset(center.x - mid, center.y - mid)
        val degreesPerDay = 360f / ring.lengthDays
        val visibleEnd = drawn.value * 360f

        rotate(-90f) {
            if (ring.delayed) {
                drawArc(delayColor, 0f, visibleEnd, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(thickness))
                return@rotate
            }
            // Round ends reach half the stroke past the arc: each arc is shortened by that and a small gap.
            val pad = Math.toDegrees(((thickness / 2 + RING_PHASE_GAP.toPx()) / mid).toDouble()).toFloat()
            ring.segments.forEach { segment ->
                val start = segment.firstDay * degreesPerDay + (if (ring.segments.size > 1) pad else 0f)
                val full = segment.days * degreesPerDay - (if (ring.segments.size > 1) pad * 2 else 0f)
                val sweep = minOf(full.coerceAtLeast(MIN_SWEEP_DEGREES), visibleEnd - start)
                if (sweep <= 0f) return@forEach
                val alpha = if (picked == null || picked == segment.kind) 1f else PICK_FADE
                drawArc(ringTone(segment.kind).copy(alpha = alpha), start, sweep, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(thickness, cap = StrokeCap.Round))
            }
        }
        if (ring.delayed) return@Canvas

        // The picked phase's name, outside the ring, read left to right: the lower half runs the other way round.
        picked?.let { kind ->
            val text = labels[kind] ?: return@let
            val segment = ring.segments.firstOrNull { it.kind == kind } ?: return@let
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = labelTypeface
                textSize = RING_LABEL_SIZE.toPx()
                textAlign = Paint.Align.CENTER
                color = labelColor.toArgb()
            }
            val middle = (segment.firstDay + segment.days / 2f) * degreesPerDay
            val flipped = middle > 90f && middle < 270f
            val outer = mid + thickness / 2
            val radius = if (flipped) outer + RING_LABEL_GAP.toPx() - paint.ascent() else outer + RING_LABEL_GAP.toPx()
            val widthDegrees = Math.toDegrees((paint.measureText(text) / radius).toDouble()).toFloat()
            drawIntoCanvas { canvas ->
                val native = canvas.nativeCanvas
                var advance = 0f
                text.forEach { char ->
                    val charWidth = paint.measureText(char.toString())
                    val offset = Math.toDegrees(((advance + charWidth / 2) / radius).toDouble()).toFloat()
                    advance += charWidth
                    native.save()
                    if (flipped) {
                        native.rotate(middle + widthDegrees / 2 - offset - 180f, center.x, center.y)
                        native.drawText(char.toString(), center.x, center.y + radius, paint)
                    } else {
                        native.rotate(middle - widthDegrees / 2 + offset, center.x, center.y)
                        native.drawText(char.toString(), center.x, center.y - radius, paint)
                    }
                    native.restore()
                }
            }
        }

        // The marker: the day in its phase's colour, with a white rim and a soft shadow.
        val angle = Math.toRadians((-90f + markerFraction.value * 360f).toDouble())
        val marker = Offset(center.x + mid * cos(angle).toFloat(), center.y + mid * sin(angle).toFloat())
        val markerRadius = MARKER_RADIUS.toPx()
        val markerAlpha = drawn.value
        drawCircle(Color.Black.copy(alpha = 0.16f * markerAlpha), radius = markerRadius + 1.dp.toPx(), center = marker + Offset(0f, 1.dp.toPx()))
        drawCircle(Color.White.copy(alpha = markerAlpha), radius = markerRadius, center = marker)
        drawCircle(animatedMarker.copy(alpha = markerAlpha), radius = markerRadius - 2.5.dp.toPx(), center = marker)
        // A fixed size, whatever the system font: the number must fit the disc.
        val label = textMeasurer.measure((ring.todayIndex + 1).toString(), markerTextStyle.copy(fontSize = (MARKER_TEXT_SP / fontScale).sp))
        drawText(label, topLeft = marker - Offset(label.size.width / 2f, label.size.height / 2f), alpha = markerAlpha)
    }
}

/** The phase of the 0-based cycle day [index]. */
private fun CycleRing.kindAt(index: Int): RingKind =
    segments.firstOrNull { index >= it.firstDay && index < it.firstDay + it.days }?.kind ?: RingKind.Other

/** The strong colour of a phase: the day marker and the chosen week day. White text passes 4.5:1 on each. */
@Composable
internal fun ringKindStrong(kind: RingKind): Color = when (kind) {
    RingKind.Menstrual, RingKind.Other -> MaterialTheme.colorScheme.primary
    RingKind.Follicular -> MaterialTheme.colorScheme.secondary
    RingKind.Fertile -> MaterialTheme.colorScheme.tertiary
    RingKind.Luteal -> Plum
}

/** The dark tone of a phase, for its name as text: 4.5:1 on the background. */
@Composable
private fun ringKindLabel(kind: RingKind): Color = when (kind) {
    RingKind.Menstrual, RingKind.Other -> MaterialTheme.colorScheme.onPrimaryContainer
    RingKind.Follicular -> MaterialTheme.colorScheme.onSecondaryContainer
    RingKind.Fertile -> MaterialTheme.colorScheme.onTertiaryContainer
    RingKind.Luteal -> OnPlumPastel
}

/** ring-pastel: the picked phase, its days and what it means; it takes the place of the next dates card. */
@Composable
private fun PhaseCard(kind: RingKind, segment: RingSegment) {
    val (name, desc) = when (kind) {
        RingKind.Menstrual -> R.string.home_ring_label_menstrual to R.string.home_phase_desc_menstrual
        RingKind.Follicular -> R.string.home_ring_label_follicular to R.string.home_phase_desc_follicular
        RingKind.Fertile -> R.string.home_ring_label_fertile to R.string.home_phase_desc_fertile
        RingKind.Luteal, RingKind.Other -> R.string.home_ring_label_luteal to R.string.home_phase_desc_luteal
    }
    val tone = ringKindLabel(kind)
    LottieCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(R.string.home_phase_days, segment.firstDay + 1, segment.firstDay + segment.days).uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = tone,
            )
            Text(stringResource(name), style = MaterialTheme.typography.titleLarge, color = tone)
            Text(stringResource(desc), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private const val RING_DRAW_MS = 700
private const val MARKER_TEXT_SP = 14f
private const val MIN_SWEEP_DEGREES = 0.5f
private const val PICK_FADE = 0.3f
private val RING_BOX = 288.dp
private val RING_THICKNESS = 16.dp
private val RING_LABEL_SPACE = 24.dp
private val RING_LABEL_GAP = 6.dp
private val RING_LABEL_SIZE = 13.dp
private val RING_PHASE_GAP = 3.dp
private val MARKER_RADIUS = 16.dp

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
        LottieAlertDialog(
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
        LottieAlertDialog(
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
