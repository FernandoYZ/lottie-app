package com.fernandoyz.lottie.presentation.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.fernandoyz.lottie.data.dailylog.DailyLogRepository
import com.fernandoyz.lottie.data.history.HistoryRepository
import com.fernandoyz.lottie.data.repository.SetupRepository
import com.fernandoyz.lottie.domain.CalendarEditing
import com.fernandoyz.lottie.domain.CalendarMarks
import com.fernandoyz.lottie.domain.CalendarMonthData
import com.fernandoyz.lottie.domain.CalendarNavigation
import com.fernandoyz.lottie.domain.ContraceptionCalendar
import com.fernandoyz.lottie.domain.ContraceptionMark
import com.fernandoyz.lottie.domain.ContraceptionSettings
import com.fernandoyz.lottie.domain.CycleDayInfo
import com.fernandoyz.lottie.domain.CyclePhase
import com.fernandoyz.lottie.domain.CyclePhases
import com.fernandoyz.lottie.domain.CycleStatistics
import com.fernandoyz.lottie.domain.DayAction
import com.fernandoyz.lottie.domain.DayMark
import com.fernandoyz.lottie.domain.HistoryChange
import com.fernandoyz.lottie.domain.HistoryWrite
import com.fernandoyz.lottie.domain.HistoryValidationError
import com.fernandoyz.lottie.domain.PeriodEstimate
import com.fernandoyz.lottie.domain.PeriodEstimation
import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

data class CalendarUiState(
    val today: LocalDate,
    val month: YearMonth = YearMonth.from(today),
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val records: List<MenstruationRecord> = emptyList(),
    val estimate: PeriodEstimate? = null,
    /** Cycles left out of the means (PREDICTIONS §5), also for the days filled when a start is tapped. */
    val excludedRecordIds: Set<Long> = emptySet(),
    /** Manual menstruation length (PREDICTIONS §6), for the days filled when a start is tapped. */
    val manualPeriodDays: Int? = null,
    /** The last change, while its "Deshacer" snackbar shows (undo-snackbars S1). */
    val undo: HistoryChange? = null,
    val rejection: HistoryValidationError? = null,
    val writeFailed: Boolean = false,
    val isWriting: Boolean = false,
    /** Day whose detail panel is open after a tap or a long press (CALENDAR_VIEW §2). */
    val selectedDay: LocalDate? = null,
    /** Daily logs by date (DAILY_LOG §5). */
    val logs: Map<LocalDate, DailyLog> = emptyMap(),
    /** contraception-calendar: what is due and what was logged as done, by date. */
    val contraceptionMarks: Map<LocalDate, ContraceptionMark> = emptyMap(),
    /** contraception S4: the method suppresses ovulation, so the legend leaves its marks out and says why. */
    val ovulationHidden: Boolean = false,
    /** Taps edit menstruations only in edit mode (CALENDAR_VIEW §2). */
    val isEditing: Boolean = false,
    /** Every calendar month, computed once per data change off the main thread (smooth-ui S2). */
    val monthData: Map<YearMonth, CalendarMonthData> = emptyMap(),
    /** Earliest month loaded while scrolling up (past-periods S1); null until the first load. */
    val loadedFrom: YearMonth? = null,
) {
    /** Months of the "Mes" list, with no lower bound (CALENDAR_VIEW §6, past-periods S1). */
    val months: List<YearMonth> by lazy { CalendarNavigation.months(records, today, loadedFrom) }

    val selectedDayInfo: CycleDayInfo? = selectedDay?.let { CyclePhases.dayInfo(it, records, estimate, today) }

    val selectedDayLog: DailyLog? = selectedDay?.let { logs[it] }

    /** Menstruation actions of the open day detail (day-detail-actions). */
    val selectedDayActions: List<DayAction> by lazy {
        selectedDay?.let { CalendarEditing.detailActions(it, records, today, periodLengthDays) }.orEmpty()
    }


    fun ovulationDaysFor(month: YearMonth): Set<LocalDate> = monthData[month]?.ovulationDays ?: CyclePhases.ovulationDays(month, records, estimate, today)

    fun fertileDaysFor(month: YearMonth): Set<LocalDate> = monthData[month]?.fertileDays ?: CyclePhases.fertileDays(month, records, estimate, today)

    fun phasesFor(month: YearMonth): Map<LocalDate, CyclePhase> = monthData[month]?.phases ?: CyclePhases.phasesFor(month, records, estimate, today)

    /** Marks for any month, so the neighbour pages show them while swiping. */
    fun marksFor(month: YearMonth): Map<LocalDate, DayMark> = monthData[month]?.marks ?: CalendarMarks.marksFor(month, records, estimate, today)

    /** Days filled when a start is tapped: adapts to the history, 6 by default (STAGE_4 §3). */
    val periodLengthDays: Int by lazy { CycleStatistics.periodLengthDays(records, today, excludedRecordIds, manualPeriodDays) }
}

/** Month calendar: a tap shows the day detail; in edit mode it registers menstruations (STAGE_4 §2, CALENDAR_VIEW §2). */
class CalendarViewModel(
    private val historyRepository: HistoryRepository,
    setupRepository: SetupRepository,
    dailyLogRepository: DailyLogRepository,
    /** The current date; a new one recomputes the calendar (v01-readiness S4). */
    today: StateFlow<LocalDate>,
    computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    /** contraception S4: a method that suppresses ovulation hides the ovulation dots and fertile days. */
    contraception: Flow<ContraceptionSettings> = flowOf(ContraceptionSettings()),
) : ViewModel() {

    private val _uiState = MutableStateFlow(CalendarUiState(today = today.value))
    val uiState: StateFlow<CalendarUiState> = _uiState.asStateFlow()

    // Earliest month the user scrolled up to (past-periods S1).
    private val loadedFrom = MutableStateFlow<YearMonth?>(null)

    init {
        viewModelScope.launch {
            try {
                combine(
                    historyRepository.records,
                    setupRepository.manualCycleLengthDays,
                    dailyLogRepository.logs,
                    combine(setupRepository.predictionAdjustments, contraception, ::Pair),
                    combine(loadedFrom, today, ::Pair),
                ) { records, manual, logs, (adjustments, contraception), (from, today) ->
                    val estimate = PeriodEstimation.estimate(records, manual, today, adjustments)
                        ?.copy(ovulationEstimated = !contraception.method.suppressesOvulation)
                    val monthData = CalendarMonthData.build(calendarMonths(records, today, from), records, estimate, today)
                    val contraceptionMarks = ContraceptionCalendar.marks(contraception, logs, today)
                    val apply: (CalendarUiState) -> CalendarUiState = { state ->
                        state.copy(
                            isLoading = false,
                            today = today,
                            records = records,
                            estimate = estimate,
                            monthData = monthData,
                            loadedFrom = from,
                            excludedRecordIds = adjustments.excludedRecordIds,
                            manualPeriodDays = adjustments.periodDays,
                            logs = logs,
                            contraceptionMarks = contraceptionMarks,
                            ovulationHidden = contraception.method.suppressesOvulation,
                        )
                    }
                    apply
                }
                    .flowOn(computeDispatcher)
                    .collect { apply ->
                        _uiState.update(apply)
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Do not log the exception: it may reference personal data.
                _uiState.update { it.copy(isLoading = false, loadFailed = true) }
            }
        }
    }

    /** Whole years, so the "Año" view (CALENDAR_VIEW §6.4) reads ready data for every mini month too. */
    private fun calendarMonths(records: List<MenstruationRecord>, today: LocalDate, from: YearMonth?): List<YearMonth> {
        val shown = CalendarNavigation.months(records, today, from)
        val first = YearMonth.of(shown.first().year, 1)
        val last = YearMonth.of(shown.last().year, 12)
        return generateSequence(first) { it.plusMonths(1) }.takeWhile { !it.isAfter(last) }.toList()
    }

    fun onMonthChanged(month: YearMonth) = _uiState.update { it.copy(month = month) }

    /** The top of "Mes" or "Año" is near: one more year above (past-periods S1). Ignored until the last load is shown. */
    fun onLoadEarlier() {
        val state = _uiState.value
        if (state.isLoading || state.loadedFrom != loadedFrom.value) return
        loadedFrom.value = CalendarNavigation.earlierStart(state.records, state.today, state.loadedFrom)
    }

    fun onDayTapped(date: LocalDate) {
        val state = _uiState.value
        if (!state.isEditing) {
            onDayLongPressed(date)
            return
        }
        if (state.isLoading || state.loadFailed || state.isWriting) return
        _uiState.update { it.copy(rejection = null, writeFailed = false) }
        perform(CalendarEditing.actionFor(date, state.records, state.today, state.periodLengthDays), state)
    }

    /** "Empezó aquí", "Terminó aquí" or "Borrar" in the day detail: closes it and writes like an edit-mode tap (day-detail-actions). */
    fun onDetailAction(action: DayAction) {
        val state = _uiState.value
        if (state.isLoading || state.loadFailed || state.isWriting) return
        _uiState.update { it.copy(selectedDay = null, rejection = null, writeFailed = false) }
        perform(action, state)
    }

    private fun perform(action: DayAction, state: CalendarUiState) {
        when (action) {
            is DayAction.Add -> writeUndoable { historyRepository.addUndoable(action.start, action.end, state.today) }
            is DayAction.ChangeEnd -> writeUndoable {
                historyRepository.updateUndoable(action.record.id, action.record.startDate, action.newEnd, state.today)
            }
            // No confirmation: "Deshacer" brings it back (undo-snackbars S2).
            is DayAction.Delete -> writeUndoable { HistoryWrite(null, historyRepository.deleteUndoable(action.record.id)) }
            DayAction.StartInFuture -> _uiState.update { it.copy(rejection = HistoryValidationError.StartInFuture) }
        }
    }

    fun onDayLongPressed(date: LocalDate) {
        if (_uiState.value.isLoading || _uiState.value.loadFailed) return
        _uiState.update { it.copy(selectedDay = date) }
    }

    fun onDismissDayDetail() = _uiState.update { it.copy(selectedDay = null) }

    fun onEditToggled() = _uiState.update { it.copy(isEditing = !it.isEditing, rejection = null, writeFailed = false) }

    fun onStartEditing() = _uiState.update { it.copy(isEditing = true) }

    /** "Deshacer": puts the history back as it was before the last change. */
    fun onUndo() {
        val state = _uiState.value
        // Another write in flight: undoing now could interleave with it (verifier advisory).
        if (state.isWriting) return
        val change = state.undo ?: return
        _uiState.update { it.copy(undo = null, rejection = null, writeFailed = false) }
        writeUndoable { HistoryWrite(historyRepository.undo(change, state.today), null) }
    }

    /** The snackbar closed without "Deshacer": the change stays. */
    fun onUndoDismissed() = _uiState.update { it.copy(undo = null) }

    /** Writes and, when it was stored, keeps what changed so it can be undone. */
    private fun writeUndoable(block: suspend () -> HistoryWrite) {
        _uiState.update { it.copy(isWriting = true) }
        viewModelScope.launch {
            try {
                val result = block()
                _uiState.update { it.copy(isWriting = false, rejection = result.error, undo = result.change ?: it.undo) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Do not log the exception: it may reference personal data.
                _uiState.update { it.copy(isWriting = false, writeFailed = true) }
            }
        }
    }

    companion object {
        fun factory(
            historyRepository: HistoryRepository,
            setupRepository: SetupRepository,
            dailyLogRepository: DailyLogRepository,
            today: StateFlow<LocalDate>,
            contraception: Flow<ContraceptionSettings>,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { CalendarViewModel(historyRepository, setupRepository, dailyLogRepository, today, contraception = contraception) }
        }
    }
}
