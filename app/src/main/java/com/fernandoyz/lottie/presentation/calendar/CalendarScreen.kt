package com.fernandoyz.lottie.presentation.calendar

import com.fernandoyz.lottie.presentation.common.LottieAlertDialog
import com.fernandoyz.lottie.presentation.common.LocalNavBarSpace
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.heading
import com.fernandoyz.lottie.presentation.common.CalendarLegendLine
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.PeriodEstimate
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import com.fernandoyz.lottie.presentation.common.PillTabs
import com.fernandoyz.lottie.presentation.common.CalendarLegend
import com.fernandoyz.lottie.domain.CalendarNavigation
import com.fernandoyz.lottie.domain.DayAction
import com.fernandoyz.lottie.domain.TodayDirection
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import com.fernandoyz.lottie.presentation.common.UndoSnackbar
import com.fernandoyz.lottie.presentation.common.formatLongDate
import com.fernandoyz.lottie.presentation.history.messageRes
import com.fernandoyz.lottie.ui.theme.LottieTheme
import java.time.LocalDate
import java.time.YearMonth

/** Months left above the first visible one when "Mes" asks for an earlier year (past-periods S1). */
private const val LOAD_EARLIER_MARGIN_MONTHS = 3

const val CALENDAR_EDIT_TAG = "calendar_edit"
const val CALENDAR_EDIT_DONE_TAG = "calendar_edit_done"
const val CALENDAR_TODAY_TAG = "calendar_today"

/** Stateful container: connects [CalendarViewModel] with the stateless [CalendarScreen]. */
@Composable
fun CalendarRoute(
    viewModel: CalendarViewModel,
    onOpenDailyLog: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    startEditing: Boolean = false,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Opened from "Editar menstruación" on Home (HOME §7.1).
    LaunchedEffect(viewModel, startEditing) { if (startEditing) viewModel.onStartEditing() }
    CalendarScreen(
        onOpenDailyLog = { date ->
            viewModel.onDismissDayDetail()
            onOpenDailyLog(date)
        },
        uiState = uiState,
        onMonthChanged = viewModel::onMonthChanged,
        onDayTapped = viewModel::onDayTapped,
        onUndo = viewModel::onUndo,
        onUndoDismissed = viewModel::onUndoDismissed,
        onLoadEarlier = viewModel::onLoadEarlier,
        onDetailAction = viewModel::onDetailAction,
        onDayLongPressed = viewModel::onDayLongPressed,
        onDismissDayDetail = viewModel::onDismissDayDetail,
        onEditToggled = viewModel::onEditToggled,
        modifier = modifier,
    )
}

@Composable
fun CalendarScreen(
    uiState: CalendarUiState,
    onMonthChanged: (YearMonth) -> Unit,
    onDayTapped: (LocalDate) -> Unit,
    onDayLongPressed: (LocalDate) -> Unit,
    onDismissDayDetail: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenDailyLog: (LocalDate) -> Unit = {},
    onEditToggled: () -> Unit = {},
    onUndo: () -> Unit = {},
    onUndoDismissed: () -> Unit = {},
    onLoadEarlier: () -> Unit = {},
    onDetailAction: (DayAction) -> Unit = {},
) {
    if (uiState.isLoading) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    if (uiState.loadFailed) {
        Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.calendar_load_error))
        }
        return
    }

    // "Mes" and "Año" (CALENDAR_VIEW §6). Both lists keep their position while switching tabs.
    val months = uiState.months
    val years = remember(months) { months.map { it.year }.distinct() }
    val currentMonthIndex = months.indexOf(YearMonth.from(uiState.today)).coerceAtLeast(0)
    val currentYearIndex = years.indexOf(uiState.today.year).coerceAtLeast(0)
    val monthState = rememberLazyListState(initialFirstVisibleItemIndex = months.indexOf(uiState.month).takeIf { it >= 0 } ?: currentMonthIndex)
    val yearState = rememberLazyListState(initialFirstVisibleItemIndex = currentYearIndex)
    var showYear by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val currentOnMonthChanged by rememberUpdatedState(onMonthChanged)
    LaunchedEffect(monthState, months) {
        // Only when scrolling stops: a state change per month while flinging made the whole list recompose (smooth-ui S2).
        snapshotFlow { if (monthState.isScrollInProgress) null else monthState.firstVisibleItemIndex }
            .filterNotNull()
            .collect { index -> months.getOrNull(index)?.let(currentOnMonthChanged) }
    }
    // No lower bound (past-periods S1): near the top, one more year is loaded above. The lists keep their
    // position because their items are keyed.
    val currentOnLoadEarlier by rememberUpdatedState(onLoadEarlier)
    // micro-interactions: the switch zooms around the month's place in the year grid ([YearGrid]).
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var zoomOrigin by remember { mutableStateOf(TransformOrigin.Center) }
    val gridMetrics = rememberYearGridMetrics(viewport.width.toFloat())
    fun pivotFor(month: YearMonth, yearTop: Float) = YearGrid.pivot(month, gridMetrics, yearTop, viewport.height.toFloat())
    fun visibleMonth() = months.getOrNull(monthState.firstVisibleItemIndex) ?: uiState.month
    fun yearTop(year: Int) = yearState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == year }?.offset?.toFloat()
    fun openYear() {
        // "Año" opens on the current year, already placed for its first frame: no jump after the zoom starts.
        // The keyed items keep it there when an earlier year is loaded above it.
        yearState.requestScrollToItem(currentYearIndex)
        zoomOrigin = pivotFor(visibleMonth(), yearTop = 0f)
        showYear = true
    }
    fun openMonth(month: YearMonth?) {
        val target = month ?: visibleMonth()
        if (month != null) monthState.requestScrollToItem(months.indexOf(month).coerceAtLeast(0))
        zoomOrigin = yearTop(target.year)?.let { pivotFor(target, it) } ?: TransformOrigin.Center
        showYear = false
    }
    LaunchedEffect(monthState, yearState, showYear) {
        val state = if (showYear) yearState else monthState
        val margin = if (showYear) 0 else LOAD_EARLIER_MARGIN_MONTHS
        snapshotFlow { state.firstVisibleItemIndex <= margin }
            .filter { it }
            .collect { currentOnLoadEarlier() }
    }
    val activeState = if (showYear) yearState else monthState
    val todayIndex = if (showYear) currentYearIndex else currentMonthIndex
    val todayDirection by remember(activeState, todayIndex) {
        derivedStateOf {
            val visible = activeState.layoutInfo.visibleItemsInfo
            if (visible.isEmpty()) null else CalendarNavigation.todayDirection(visible.first().index, visible.last().index, todayIndex)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        var showLegend by rememberSaveable { mutableStateOf(false) }
        // calendar-redesign: the large title shares its row with "Editar", so no space is spent on a top bar.
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
            Text(
                stringResource(R.string.calendar_title),
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp).semantics { heading() },
            )
            // Editing applies to days, so it lives in "Mes" (CALENDAR_VIEW §2). Spoken as "Editar menstruaciones".
            if (!showYear) {
                val editLabel = stringResource(if (uiState.isEditing) R.string.calendar_edit_done else R.string.calendar_edit)
                TextButton(
                    onClick = onEditToggled,
                    // The tag goes before clearAndSetSemantics, which would otherwise drop it.
                    modifier = Modifier
                        .testTag(if (uiState.isEditing) CALENDAR_EDIT_DONE_TAG else CALENDAR_EDIT_TAG)
                        .clearAndSetSemantics {
                            text = AnnotatedString(editLabel)
                            role = Role.Button
                            onClick { onEditToggled(); true }
                        },
                ) {
                    Text(
                        stringResource(if (uiState.isEditing) R.string.calendar_edit_done else R.string.calendar_edit_short),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PillTabs(
                labels = listOf(stringResource(R.string.calendar_tab_month), stringResource(R.string.calendar_tab_year)),
                selectedIndex = if (showYear) 1 else 0,
                onSelect = { index ->
                    val year = index == 1
                    if (showYear != year) {
                        if (year) openYear() else openMonth(null)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            // One compact line; tapping it opens the full legend.
            CalendarLegendLine(onClick = { showLegend = true }, ovulationHidden = uiState.ovulationHidden)
        }
        if (uiState.isEditing) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Icon(painterResource(R.drawable.ic_solar_pen_linear), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                Text(text = stringResource(R.string.calendar_edit_hint), style = MaterialTheme.typography.bodyMedium)
            }
        }

        val message = uiState.rejection?.let { stringResource(it.messageRes()) }
            ?: if (uiState.writeFailed) stringResource(R.string.calendar_write_error) else null
        if (message != null) {
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        // micro-interactions: "Año" shrinks the month into its place in the year grid while the year settles in,
        // "Mes" grows it back out of the tapped (or visible) month, so the switch reads as one calendar.
        AnimatedContent(
            targetState = showYear,
            transitionSpec = {
                val origin = zoomOrigin
                val spec = tween<Float>(VIEW_SWITCH_MS)
                if (targetState) {
                    (fadeIn(spec) + scaleIn(spec, initialScale = YEAR_ZOOM, transformOrigin = origin)) togetherWith
                        (fadeOut(spec) + scaleOut(spec, targetScale = MONTH_ZOOM, transformOrigin = origin))
                } else {
                    (fadeIn(spec) + scaleIn(spec, initialScale = MONTH_ZOOM, transformOrigin = origin)) togetherWith
                        (fadeOut(spec) + scaleOut(spec, targetScale = YEAR_ZOOM, transformOrigin = origin))
                }
            },
            label = "month or year",
            modifier = Modifier.weight(1f).onSizeChanged { viewport = it },
        ) { year ->
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (year) {
                    YearList(
                        years = years,
                        state = yearState,
                        today = uiState.today,
                        marksFor = uiState::marksFor,
                        ovulationDaysFor = uiState::ovulationDaysFor,
                        onMonthClick = ::openMonth,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    MonthList(
                        months = months,
                        state = monthState,
                        today = uiState.today,
                        marksFor = uiState::marksFor,
                        onDayClick = onDayTapped,
                        onDayLongClick = onDayLongPressed,
                        ovulationDaysFor = uiState::ovulationDaysFor,
                        fertileDaysFor = uiState::fertileDaysFor,
                        logs = uiState.logs,
                        contraceptionMarks = uiState.contraceptionMarks,
                        phasesFor = uiState::phasesFor,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (showLegend) {
            LottieAlertDialog(
                onDismissRequest = { showLegend = false },
                title = { Text(stringResource(R.string.calendar_legend_title)) },
                text = {
                    CalendarLegend(
                        contraceptionMarks = uiState.contraceptionMarks.values,
                        logs = uiState.logs.values,
                        ovulationHidden = uiState.ovulationHidden,
                    )
                },
                confirmButton = { TextButton(onClick = { showLegend = false }) { Text(stringResource(R.string.action_close)) } },
            )
        }
    }
    UndoSnackbar(uiState.undo, onUndo, onUndoDismissed, Modifier.align(Alignment.BottomCenter).padding(bottom = LocalNavBarSpace.current))
    // "Hoy" only when the current month (or year) is off screen, pointing towards it (CALENDAR_VIEW §6.3).
    todayDirection?.let { direction ->
        val todayLabel = stringResource(R.string.calendar_today)
        // Material 3 hides the text from screen readers here, so the button gets its name explicitly.
        ExtendedFloatingActionButton(
            onClick = { scope.launch { activeState.animateScrollToItem(todayIndex) } },
            icon = { Icon(painterResource(if (direction == TodayDirection.Up) R.drawable.ic_solar_alt_arrow_up_linear else R.drawable.ic_solar_alt_arrow_down_linear), contentDescription = null) },
            text = { Text(todayLabel, fontWeight = FontWeight.Bold) },
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.align(Alignment.BottomEnd).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp + LocalNavBarSpace.current)
                .semantics { contentDescription = todayLabel }
                .testTag(CALENDAR_TODAY_TAG),
        )
    }
    }

    uiState.selectedDay?.let { date ->
        DayDetailSheet(
            date = date,
            mark = uiState.marksFor(YearMonth.from(date))[date],
            info = uiState.selectedDayInfo,
            log = uiState.selectedDayLog,
            onOpenDailyLog = if (date.isAfter(uiState.today)) null else { { onOpenDailyLog(date) } },
            onDismiss = onDismissDayDetail,
            actions = uiState.selectedDayActions,
            onAction = onDetailAction,
            contraception = uiState.contraceptionMarks[date],
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun CalendarScreenPreview() {
    LottieTheme {
        CalendarScreen(
            uiState = CalendarUiState(
                today = LocalDate.of(2026, 6, 15),
                isLoading = false,
                records = listOf(MenstruationRecord(1, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 4))),
                estimate = PeriodEstimate(LocalDate.of(2026, 6, 29), LocalDate.of(2026, 7, 2), isPast = false, isApproximate = true),
            ),
            onMonthChanged = {},
            onDayTapped = {},
            onDayLongPressed = {},
            onDismissDayDetail = {},
        )
    }
}
private const val VIEW_SWITCH_MS = 280

/** The month view's size when it sits in the year grid: about one mini month of three columns. */
private const val MONTH_ZOOM = 0.35f

/** The year view starts (or ends) slightly larger, so it settles around the month. */
private const val YEAR_ZOOM = 1.12f
