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
import com.fernandoyz.lottie.domain.CycleDayInfo
import com.fernandoyz.lottie.domain.CyclePhase
import com.fernandoyz.lottie.domain.CyclePhases
import com.fernandoyz.lottie.domain.CycleStatistics
import com.fernandoyz.lottie.domain.DayAction
import com.fernandoyz.lottie.domain.DayMark
import com.fernandoyz.lottie.domain.HistoryValidationError
import com.fernandoyz.lottie.domain.PeriodEstimate
import com.fernandoyz.lottie.domain.PeriodEstimation
import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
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
    /** Record waiting for delete confirmation after its start day was tapped. */
    val pendingDelete: MenstruationRecord? = null,
    val rejection: HistoryValidationError? = null,
    val writeFailed: Boolean = false,
    val isWriting: Boolean = false,
    /** Day whose detail panel is open after a tap or a long press (CALENDAR_VIEW §2). */
    val selectedDay: LocalDate? = null,
    /** Daily logs by date (DAILY_LOG §5). */
    val logs: Map<LocalDate, DailyLog> = emptyMap(),
    /** Taps edit menstruations only in edit mode (CALENDAR_VIEW §2). */
    val isEditing: Boolean = false,
) {
    val selectedDayInfo: CycleDayInfo? = selectedDay?.let { CyclePhases.dayInfo(it, records, estimate, today) }

    val selectedDayLog: DailyLog? = selectedDay?.let { logs[it] }

    val loggedDays: Set<LocalDate> = logs.keys

    fun ovulationDaysFor(month: YearMonth): Set<LocalDate> = CyclePhases.ovulationDays(month, records, estimate, today)

    fun fertileDaysFor(month: YearMonth): Set<LocalDate> = CyclePhases.fertileDays(month, records, estimate, today)

    fun phasesFor(month: YearMonth): Map<LocalDate, CyclePhase> = CyclePhases.phasesFor(month, records, estimate, today)

    /** Cycle day of each day with cycle data, same calculation as the day detail (CALENDAR_VIEW §4). */
    fun cycleDaysFor(month: YearMonth): Map<LocalDate, Int> = (1..month.lengthOfMonth())
        .map(month::atDay)
        .mapNotNull { date -> CyclePhases.dayInfo(date, records, estimate, today)?.let { date to it.cycleDay } }
        .toMap()

    /** Marks for any month, so the neighbour pages show them while swiping. */
    fun marksFor(month: YearMonth): Map<LocalDate, DayMark> = CalendarMarks.marksFor(month, records, estimate, today)

    val marks: Map<LocalDate, DayMark> = marksFor(month)

    /** Days filled when a start is tapped: adapts to the history, 6 by default (STAGE_4 §3). */
    val periodLengthDays: Int = CycleStatistics.periodLengthDays(records, today, excludedRecordIds, manualPeriodDays)
}

/** Month calendar: a tap shows the day detail; in edit mode it registers menstruations (STAGE_4 §2, CALENDAR_VIEW §2). */
class CalendarViewModel(
    private val historyRepository: HistoryRepository,
    setupRepository: SetupRepository,
    dailyLogRepository: DailyLogRepository,
    clock: Clock,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CalendarUiState(today = LocalDate.now(clock)))
    val uiState: StateFlow<CalendarUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                combine(
                    historyRepository.records,
                    setupRepository.manualCycleLengthDays,
                    dailyLogRepository.logs,
                    setupRepository.predictionAdjustments,
                ) { records, manual, logs, adjustments ->
                    { state: CalendarUiState ->
                        state.copy(
                            isLoading = false,
                            records = records,
                            estimate = PeriodEstimation.estimate(records, manual, state.today, adjustments),
                            excludedRecordIds = adjustments.excludedRecordIds,
                            manualPeriodDays = adjustments.periodDays,
                            logs = logs,
                        )
                    }
                }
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

    fun onMonthChanged(month: YearMonth) = _uiState.update { it.copy(month = month) }

    fun onDayTapped(date: LocalDate) {
        val state = _uiState.value
        if (!state.isEditing) {
            onDayLongPressed(date)
            return
        }
        if (state.isLoading || state.loadFailed || state.isWriting || state.pendingDelete != null) return
        _uiState.update { it.copy(rejection = null, writeFailed = false) }

        when (val action = CalendarEditing.actionFor(date, state.records, state.today, state.periodLengthDays)) {
            is DayAction.Add -> write { historyRepository.add(action.start, action.end, state.today) }
            is DayAction.ChangeEnd -> write {
                historyRepository.update(action.record.id, action.record.startDate, action.newEnd, state.today)
            }
            is DayAction.Delete -> _uiState.update { it.copy(pendingDelete = action.record) }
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

    fun onConfirmDelete() {
        val record = _uiState.value.pendingDelete ?: return
        _uiState.update { it.copy(pendingDelete = null) }
        write {
            historyRepository.delete(record.id)
            null
        }
    }

    fun onDismissDelete() = _uiState.update { it.copy(pendingDelete = null) }

    private fun write(block: suspend () -> HistoryValidationError?) {
        _uiState.update { it.copy(isWriting = true) }
        viewModelScope.launch {
            try {
                val error = block()
                _uiState.update { it.copy(isWriting = false, rejection = error) }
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
            clock: Clock,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { CalendarViewModel(historyRepository, setupRepository, dailyLogRepository, clock) }
        }
    }
}
