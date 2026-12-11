package com.fernandoyz.lottie.presentation.history

import kotlinx.coroutines.flow.first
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
import com.fernandoyz.lottie.domain.ContraceptionSettings
import com.fernandoyz.lottie.domain.CycleDayInfo
import com.fernandoyz.lottie.domain.CyclePhase
import com.fernandoyz.lottie.domain.CycleHistory
import com.fernandoyz.lottie.domain.CycleSummary
import com.fernandoyz.lottie.domain.CyclePhases
import com.fernandoyz.lottie.domain.CycleStatistics
import com.fernandoyz.lottie.domain.DailyLogEditing
import com.fernandoyz.lottie.domain.DayAction
import com.fernandoyz.lottie.domain.DayMark
import com.fernandoyz.lottie.domain.HistoryChange
import com.fernandoyz.lottie.domain.HistoryWrite
import com.fernandoyz.lottie.domain.HistoryValidationError
import com.fernandoyz.lottie.domain.HomeAction
import com.fernandoyz.lottie.domain.HomeHeadline
import com.fernandoyz.lottie.domain.HomeStatus
import com.fernandoyz.lottie.domain.PeriodEstimate
import com.fernandoyz.lottie.domain.PeriodEstimation
import com.fernandoyz.lottie.domain.PredictionAdjustments
import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.model.SexActivity
import com.fernandoyz.lottie.domain.model.Symptom
import com.fernandoyz.lottie.domain.ContraceptiveMethod
import com.fernandoyz.lottie.domain.MenstruationButton
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

data class HistoryUiState(
    val today: LocalDate,
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    /** Newest first. */
    val records: List<MenstruationRecord> = emptyList(),
    /** Null without records (STAGE_3 §3). */
    val estimate: PeriodEstimate? = null,
    /** Today already has a daily log: Home says "Editar registro de hoy" (DAILY_LOG §5). */
    val hasTodayLog: Boolean = false,
    val isWriting: Boolean = false,
    val writeFailed: Boolean = false,
    val rejection: HistoryValidationError? = null,
    /** Daily logs by date, for the week marks and the day detail. */
    val logs: Map<LocalDate, DailyLog> = emptyMap(),
    /** Week day whose detail is open (HOME §7.2). */
    val selectedDay: LocalDate? = null,
    /** home-day-focus: week day Home is showing instead of today; null means today. */
    val focusedDay: LocalDate? = null,
    /** "¿Retraso?" and the excluded cycles (PREDICTIONS §5). */
    val adjustments: PredictionAdjustments = PredictionAdjustments(),
    /** The last change from Home, while its "Deshacer" snackbar shows (undo-snackbars S1). */
    val undo: HistoryChange? = null,
    /** "Ocultar contenido sexual" (SECURITY §5): Home's third button is not "Sexo". */
    val hideSexualContent: Boolean = false,
    /** A contraceptive method is set (contraception S1). */
    val hasContraceptionMethod: Boolean = false,
) {
    /** home-actions S2: the day Home's buttons act on, the focused one or today. */
    val actionDay: LocalDate get() = focusedDay ?: today

    /** home-actions S1, S2: the "Menstruación" button of [actionDay]; null on a future day. */
    val menstruationButton: MenstruationButton? by lazy {
        val periodLength = CycleStatistics.periodLengthDays(records, today, adjustments.excludedRecordIds, adjustments.periodDays)
        MenstruationButton.forDay(actionDay, records, today, periodLength)
    }

    /** home-actions S1: Home's third button. */
    val quickLog: QuickLog
        get() = when {
            !hideSexualContent -> QuickLog.Sex
            hasContraceptionMethod -> QuickLog.Contraception
            else -> QuickLog.Symptoms
        }

    /** The log of [actionDay], for the quick buttons' selections. */
    val actionDayLog: DailyLog? get() = logs[actionDay]

    /** Ring, headline, phase and main action of Home (HOME §2-§5). */
    val homeStatus: HomeStatus by lazy { HomeStatus.of(records, estimate, today) }

    /** home-day-focus: ring, centre and chips of [focusedDay]; the buttons and the dates card keep [homeStatus]. */
    val focusStatus: HomeStatus by lazy {
        focusedDay?.let { HomeStatus.forDay(records, estimate, it, today) } ?: homeStatus
    }

    /**
     * History tab (STATISTICS §2-§3): history-only means, so a manual cycle length does not change them.
     * Excluded cycles are left out, as in the estimate (PREDICTIONS §5).
     */
    val averageCycleLengthDays: Int? by lazy { CycleStatistics.averageCycleLengthDays(records, adjustments.excludedRecordIds) }

    val averagePeriodLengthDays: Int? by lazy { CycleStatistics.averagePeriodLengthDays(records, today, adjustments.excludedRecordIds) }

    /** Starts of the cycles left out of the means; the current one never is. */
    val excludedStarts: Set<LocalDate> by lazy {
        CycleStatistics.effectiveExclusions(records, adjustments.excludedRecordIds)
        .let { ids -> records.filter { it.id in ids }.map { it.startDate }.toSet() }
    }

    /** Every past cycle is excluded, so there is no mean although there are enough menstruations. */
    val allCyclesExcluded: Boolean by lazy {
        averageCycleLengthDays == null && records.size >= 2 &&
            records.map { it.startDate }.sorted().dropLast(1).all { it in excludedStarts }
    }

    /** No mean although there are enough menstruations, because the cycles left are over [CycleStatistics.MAX_CYCLE_LENGTH_DAYS]. */
    val cyclesTooLong: Boolean by lazy { averageCycleLengthDays == null && records.size >= 2 && !allCyclesExcluded }

    /** "¿Retraso?" is offered while Home shows "Menstruación estimada hoy" or "Retraso de N días" (PREDICTIONS §5.1). */
    val canDelay: Boolean by lazy { homeStatus.headline.let { it is HomeHeadline.PeriodToday || it is HomeHeadline.Delay } }

    val cycles: List<CycleSummary> by lazy { CycleHistory.cycles(records, estimate, today) }

    /** Current week, Monday to Sunday (HOME §7.2). */
    val week: List<LocalDate> = today.with(DayOfWeek.MONDAY).let { monday -> (0L..6L).map(monday::plusDays) }

    val selectedDayInfo: CycleDayInfo? by lazy { selectedDay?.let { CyclePhases.dayInfo(it, records, estimate, today) } }

    val selectedDayLog: DailyLog? = selectedDay?.let { logs[it] }

    fun marksFor(month: YearMonth): Map<LocalDate, DayMark> = CalendarMarks.marksFor(month, records, estimate, today)

    fun ovulationDaysFor(month: YearMonth): Set<LocalDate> = CyclePhases.ovulationDays(month, records, estimate, today)

    fun fertileDaysFor(month: YearMonth): Set<LocalDate> = CyclePhases.fertileDays(month, records, estimate, today)

    fun phasesFor(month: YearMonth): Map<LocalDate, CyclePhase> = CyclePhases.phasesFor(month, records, estimate, today)
}

/** home-actions S1: Home's third button. */
enum class QuickLog { Sex, Contraception, Symptoms }

/** Home and History: estimate, history and the Home main action (HOME §5). Other edits happen in the calendar. */
class HistoryViewModel(
    private val repository: HistoryRepository,
    private val setupRepository: SetupRepository,
    private val dailyLogRepository: DailyLogRepository,
    /** The current date; a new one recomputes Home and History (v01-readiness S4). */
    private val today: StateFlow<LocalDate>,
    // The estimate is computed off the main thread (smooth-ui S3).
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    /** contraception S4: a method that suppresses ovulation hides the ovulation-based estimates. */
    private val contraception: Flow<ContraceptionSettings> = flowOf(ContraceptionSettings()),
    /** home-actions S1: "Ocultar contenido sexual" changes Home's third button. */
    private val hideSexualContent: Flow<Boolean> = flowOf(false),
) : ViewModel() {

    private val _uiState = MutableStateFlow(HistoryUiState(today = today.value))
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
    }

    fun retry() = load()

    /**
     * "Menstruación" (HOME §5, home-actions S2): starts or finishes the menstruation on the action day, today or a
     * focused past day, as the calendar would. "Deshacer" protects it, no confirmation (home-less-text).
     */
    fun onMainActionTapped() {
        val state = _uiState.value
        if (state.isLoading || state.loadFailed || state.isWriting) return
        _uiState.update { it.copy(writeFailed = false, rejection = null) }

        when (val button = state.menstruationButton) {
            is MenstruationButton.Finish ->
                writeUndoable { repository.updateUndoable(button.record.id, button.record.startDate, button.end, state.today) }

            is MenstruationButton.Start -> when (val day = button.action) {
                is DayAction.Add -> writeUndoable { repository.addUndoable(day.start, day.end, state.today) }
                is DayAction.ChangeEnd -> writeUndoable { repository.updateUndoable(day.record.id, day.record.startDate, day.newEnd, state.today) }
                // Start is only built for an empty day up to today.
                is DayAction.Delete, DayAction.StartInFuture -> Unit
            }

            // The screen opens the calendar in edit mode instead (HOME §7.1); a future day has no button.
            MenstruationButton.Edit, null -> Unit
        }
    }

    /** home-actions S1: "Sexo" adds or removes [activity] on the action day. */
    fun onSexToggled(activity: SexActivity) = updateActionDayLog { DailyLogEditing.toggleSex(it, activity) }

    /** home-actions S1: "Síntomas" adds or removes [symptom] on the action day. */
    fun onSymptomToggled(symptom: Symptom) = updateActionDayLog { DailyLogEditing.toggleSymptom(it, symptom) }

    /** home-actions S1: "Anticonceptivo" marks the method's event of the action day as done, or not. */
    fun onContraceptionToggled() = updateActionDayLog { it.copy(contraception = !it.contraception) }

    /**
     * Changes the action day's log keeping the rest of it. A failed write is not shown here: the daily log
     * screen reports its own errors. A future day is never written.
     */
    private val logWriteLock = Mutex()

    private fun updateActionDayLog(change: (DailyLog) -> DailyLog) {
        val state = _uiState.value
        val day = state.actionDay
        if (day.isAfter(state.today)) return
        viewModelScope.launch {
            try {
                // Quick taps in a sheet must not read the same log and overwrite each other.
                logWriteLock.withLock {
                    val current = dailyLogRepository.logs.first()[day] ?: DailyLog(day)
                    dailyLogRepository.save(change(current))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Do not log: the log is personal data.
            }
        }
    }

    fun onDayTapped(date: LocalDate) {
        if (_uiState.value.isLoading || _uiState.value.loadFailed) return
        _uiState.update { it.copy(selectedDay = date) }
    }

    fun onDismissDayDetail() = _uiState.update { it.copy(selectedDay = null) }

    /** home-day-focus: Home shows [date]; focusing today goes back to today. */
    fun onDayFocused(date: LocalDate) {
        if (_uiState.value.isLoading || _uiState.value.loadFailed) return
        _uiState.update { it.copy(focusedDay = date.takeIf { day -> day != it.today }) }
    }

    /** home-day-focus: "Volver a hoy". */
    fun onFocusToday() = _uiState.update { it.copy(focusedDay = null) }

    /**
     * home-ux: the action day's mood from Home in one tap (today, or the focused past day since home-actions S2);
     * the chosen level again clears it. The rest of the day's log is kept.
     */
    fun onTodayMood(level: Int) = updateActionDayLog { it.copy(moodLevel = if (it.moodLevel == level) null else level) }

    /** "Mover a mañana" (PREDICTIONS §5.1): the estimated start becomes tomorrow until a new menstruation is registered. */
    fun onDelayToTomorrow() {
        val state = _uiState.value
        val latest = state.records.maxByOrNull { it.startDate } ?: return
        if (!state.canDelay || state.isWriting) return
        saveSetting { setupRepository.delayEstimate(latest.startDate, state.today.plusDays(1)) }
    }

    /** "Excluir de la predicción" for the past cycle starting on [start] (PREDICTIONS §5.2). */
    fun onCycleExcludedChanged(start: LocalDate, excluded: Boolean) {
        val state = _uiState.value
        val record = state.records.firstOrNull { it.startDate == start } ?: return
        if (record.startDate == state.records.maxOf { it.startDate }) return
        saveSetting { setupRepository.setCycleExcluded(record.id, excluded) }
    }

    private fun saveSetting(block: suspend () -> Unit) = write {
        block()
        null
    }

    /** "Deshacer": puts the history back as it was before the last change. */
    fun onUndo() {
        val state = _uiState.value
        // Another write in flight: undoing now could interleave with it (verifier advisory).
        if (state.isWriting) return
        val change = state.undo ?: return
        _uiState.update { it.copy(undo = null, rejection = null, writeFailed = false) }
        write { repository.undo(change, state.today) }
    }

    /** The snackbar closed without "Deshacer": the change stays. */
    fun onUndoDismissed() = _uiState.update { it.copy(undo = null) }

    /** Writes and, when it was stored, keeps what changed so it can be undone. */
    private fun writeUndoable(block: suspend () -> HistoryWrite) = write {
        val result = block()
        result.change?.let { change -> _uiState.update { it.copy(undo = change) } }
        result.error
    }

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

    private fun load() {
        loadJob?.cancel()
        _uiState.update { it.copy(isLoading = true, loadFailed = false) }
        loadJob = viewModelScope.launch {
            try {
                repository.seedInitialRecordIfNeeded()
                combine(
                    repository.records,
                    setupRepository.manualCycleLengthDays,
                    dailyLogRepository.logs,
                    combine(setupRepository.predictionAdjustments, contraception, hideSexualContent, ::Triple),
                    today,
                ) { records, manual, logs, (adjustments, contraception, hideSexual), today ->
                    val estimate = PeriodEstimation.estimate(records, manual, today, adjustments)
                        ?.copy(ovulationEstimated = !contraception.method.suppressesOvulation)
                    Loaded(today, records, estimate, logs, adjustments, hideSexual, contraception.method != ContraceptiveMethod.None)
                }
                    .flowOn(computeDispatcher)
                    .collect { loaded ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                today = loaded.today,
                                records = loaded.records,
                                estimate = loaded.estimate,
                                adjustments = loaded.adjustments,
                                hasTodayLog = loaded.today in loaded.logs,
                                logs = loaded.logs,
                                hideSexualContent = loaded.hideSexualContent,
                                hasContraceptionMethod = loaded.hasContraceptionMethod,
                            )
                        }
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Do not log the exception: it may reference personal data.
                _uiState.update { it.copy(isLoading = false, loadFailed = true) }
            }
        }
    }

    companion object {
        fun factory(
            repository: HistoryRepository,
            setupRepository: SetupRepository,
            dailyLogRepository: DailyLogRepository,
            today: StateFlow<LocalDate>,
            contraception: Flow<ContraceptionSettings>,
            hideSexualContent: Flow<Boolean> = flowOf(false),
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                HistoryViewModel(repository, setupRepository, dailyLogRepository, today, contraception = contraception, hideSexualContent = hideSexualContent)
            }
        }
    }
}

private data class Loaded(
    val today: LocalDate,
    val records: List<MenstruationRecord>,
    val estimate: PeriodEstimate?,
    val logs: Map<LocalDate, DailyLog>,
    val adjustments: PredictionAdjustments,
    val hideSexualContent: Boolean,
    val hasContraceptionMethod: Boolean,
)
