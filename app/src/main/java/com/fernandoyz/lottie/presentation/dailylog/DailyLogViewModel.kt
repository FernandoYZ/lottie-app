package com.fernandoyz.lottie.presentation.dailylog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.fernandoyz.lottie.data.dailylog.DailyLogRepository
import com.fernandoyz.lottie.data.dailylog.LogLayoutRepository
import com.fernandoyz.lottie.domain.Contraception
import com.fernandoyz.lottie.domain.ContraceptionSettings
import com.fernandoyz.lottie.domain.ContraceptiveEvent
import com.fernandoyz.lottie.domain.ContraceptiveMethod
import com.fernandoyz.lottie.domain.LogCategory
import com.fernandoyz.lottie.domain.LogLayout
import com.fernandoyz.lottie.domain.QuickLog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import com.fernandoyz.lottie.data.history.HistoryRepository
import com.fernandoyz.lottie.data.privacy.PrivacyRepository
import com.fernandoyz.lottie.data.repository.SetupRepository
import com.fernandoyz.lottie.domain.CyclePhase
import com.fernandoyz.lottie.domain.CyclePhases
import com.fernandoyz.lottie.domain.PeriodEstimate
import com.fernandoyz.lottie.domain.PeriodEstimation
import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

data class DailyLogUiState(
    val today: LocalDate,
    val date: LocalDate,
    val log: DailyLog = DailyLog(date),
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val writeFailed: Boolean = false,
    val records: List<MenstruationRecord> = emptyList(),
    val estimate: PeriodEstimate? = null,
    /** Cards shown on the log, in order (DAILY_LOG §9). */
    val layout: LogLayout = LogLayout.DEFAULT,
    /** Non-null while "Modificar categorías" is open: the unsaved changes. */
    val categoryDraft: LogLayout? = null,
    val confirmReset: Boolean = false,
    val layoutSaveFailed: Boolean = false,
    /** "Lo que más registras" (DAILY_LOG §10.2); empty hides the row. */
    val quickOptions: List<Any> = emptyList(),
    val quickByPhase: Boolean = false,
    /** "Ocultar contenido sexual" (SECURITY §5). */
    val hideSexualContent: Boolean = false,
    /** contraception S3: without a method the contraception card is not shown. */
    val contraceptionMethod: ContraceptiveMethod = ContraceptiveMethod.None,
    /** What the method asks for on [date]; null asks the generic question. */
    val contraceptionEvent: ContraceptiveEvent? = null,
) {
    private val dayInfo = CyclePhases.dayInfo(date, records, estimate, today)

    /**
     * Cards shown on the log, search and quick row: the layout without hidden sexual content, with Flow
     * first while the menstruation lasts, registered or estimated (short-daily-log S2), and without
     * Contraception while no method is set (contraception S3).
     */
    val shownCategories: List<LogCategory> = layout.forDay(menstruation = dayInfo?.phase == CyclePhase.Menstrual)
        .let { if (hideSexualContent) it - LogCategory.Sex else it }
        .let { if (contraceptionMethod == ContraceptiveMethod.None) it - LogCategory.Contraception else it }

    /** Future days cannot be logged (DAILY_LOG §3). */
    val canGoNext: Boolean = date.isBefore(today)

    val cycleDay: Int? = dayInfo?.cycleDay
}

/**
 * Log screen for one day (DAILY_LOG §3). Each tap is shown at once and saved in order; when a save
 * fails the screen goes back to the last stored state and shows the error.
 */
class DailyLogViewModel(
    private val repository: DailyLogRepository,
    historyRepository: HistoryRepository,
    setupRepository: SetupRepository,
    private val layoutRepository: LogLayoutRepository,
    /** The current date; after midnight the open day stays and the next one becomes reachable (v01-readiness S4). */
    today: StateFlow<LocalDate>,
    initialDate: LocalDate,
    privacyRepository: PrivacyRepository? = null,
    // Quick suggestions read every stored log, so they are computed off the main thread (smooth-ui S4).
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    /** contraception S3: the chosen method; none when not passed. */
    contraceptionSettings: Flow<ContraceptionSettings> = flowOf(ContraceptionSettings()),
) : ViewModel() {

    private val _uiState = MutableStateFlow(DailyLogUiState(today = today.value, date = minOf(initialDate, today.value)))
    val uiState: StateFlow<DailyLogUiState> = _uiState.asStateFlow()

    private val writeLock = Mutex()
    private var stored: DailyLog = _uiState.value.log
    private var loadJob: Job? = null

    init {
        // On its own, so the next day becomes reachable even when the cycle data fails to load.
        viewModelScope.launch { today.collect { date -> _uiState.update { it.copy(today = date) } } }
        viewModelScope.launch {
            try {
                combine(
                    historyRepository.records,
                    setupRepository.manualCycleLengthDays,
                    setupRepository.predictionAdjustments,
                    today,
                ) { records, manual, adjustments, today ->
                    records to PeriodEstimation.estimate(records, manual, today, adjustments)
                }.collect { (records, estimate) -> _uiState.update { it.copy(records = records, estimate = estimate) } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The cycle day is optional: the log still works without it. Never log personal data.
            }
        }
        viewModelScope.launch {
            try {
                layoutRepository.layout.collect { layout -> _uiState.update { it.copy(layout = layout) } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Every card stays visible: the log still works with the default layout.
            }
        }
        viewModelScope.launch {
            try {
                // Recalculated from the stored logs: nothing new is saved (DAILY_LOG §10.3).
                val inputs = _uiState.map { QuickInputs(it.date, it.records, it.estimate, it.shownCategories, it.today) }.distinctUntilChanged()
                combine(repository.logs, inputs) { logs, input ->
                    QuickLog.suggest(input.date, logs, input.records, input.estimate, input.visible, input.today)
                }.flowOn(computeDispatcher).distinctUntilChanged().collect { quick ->
                    _uiState.update { it.copy(quickOptions = quick.options, quickByPhase = quick.byPhase) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The quick row is optional: the log still works without it. Never log personal data.
            }
        }
        viewModelScope.launch {
            try {
                // contraception S3: injections and custom intervals count from the latest earlier logged day.
                val dates = _uiState.map { it.date }.distinctUntilChanged()
                combine(contraceptionSettings, repository.logs, dates) { settings, logs, date ->
                    val lastLogged = logs.values.filter { it.contraception && it.date.isBefore(date) }.maxOfOrNull { it.date }
                    settings.method to Contraception.eventOn(settings, date, lastLogged)
                }.flowOn(computeDispatcher).distinctUntilChanged().collect { (method, event) ->
                    _uiState.update { it.copy(contraceptionMethod = method, contraceptionEvent = event) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Without the setting the card stays hidden; the rest of the log still works.
            }
        }
        privacyRepository?.let { privacy ->
            viewModelScope.launch {
                try {
                    privacy.hideSexualContent.collect { hide -> _uiState.update { it.copy(hideSexualContent = hide) } }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Fails closed: if the setting cannot be read, sexual content stays hidden.
                    _uiState.update { it.copy(hideSexualContent = true) }
                }
            }
        }
        load(_uiState.value.date)
    }

    private data class QuickInputs(
        val date: LocalDate,
        val records: List<MenstruationRecord>,
        val estimate: PeriodEstimate?,
        val visible: List<LogCategory>,
        val today: LocalDate,
    )

    fun onEditCategories() = _uiState.update { it.copy(categoryDraft = it.layout, layoutSaveFailed = false) }

    /** A change in "Modificar categorías"; only saved with [onCategoriesDone] (DAILY_LOG §9.4). */
    fun onCategoriesChanged(change: (LogLayout) -> LogLayout) =
        _uiState.update { state -> state.categoryDraft?.let { state.copy(categoryDraft = change(it)) } ?: state }

    fun onCategoriesCancel() = _uiState.update { it.copy(categoryDraft = null, confirmReset = false, layoutSaveFailed = false) }

    fun onResetRequested() = _uiState.update { it.copy(confirmReset = it.categoryDraft != null) }

    fun onResetDismissed() = _uiState.update { it.copy(confirmReset = false) }

    fun onResetConfirmed() = _uiState.update { state ->
        state.copy(confirmReset = false, categoryDraft = state.categoryDraft?.let { LogLayout.DEFAULT })
    }

    fun onCategoriesDone() {
        val draft = _uiState.value.categoryDraft ?: return
        _uiState.update { it.copy(layoutSaveFailed = false) }
        viewModelScope.launch {
            try {
                layoutRepository.save(draft)
                _uiState.update { it.copy(layout = draft, categoryDraft = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(layoutSaveFailed = true) }
            }
        }
    }

    fun onPreviousDay() = load(_uiState.value.date.minusDays(1))

    fun onNextDay() {
        if (_uiState.value.canGoNext) load(_uiState.value.date.plusDays(1))
    }

    fun retry() = load(_uiState.value.date)

    /** Applies a chip or note change (see DailyLogEditing) and saves it. */
    fun onEdit(edit: (DailyLog) -> DailyLog) {
        val state = _uiState.value
        if (state.isLoading || state.loadFailed) return
        val updated = edit(state.log)
        _uiState.update { it.copy(log = updated, writeFailed = false) }

        viewModelScope.launch {
            writeLock.withLock {
                try {
                    repository.save(updated)
                    if (updated.date == _uiState.value.date) stored = updated
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Do not log the exception: it may reference personal data.
                    _uiState.update { if (it.date == updated.date) it.copy(log = stored, writeFailed = true) else it }
                }
            }
        }
    }

    private fun load(date: LocalDate) {
        loadJob?.cancel()
        _uiState.update { it.copy(date = date, log = DailyLog(date), isLoading = true, loadFailed = false, writeFailed = false) }
        loadJob = viewModelScope.launch {
            try {
                // Wait for pending saves so a day re-opened right away shows them. Mapping every stored day
                // is heavy with years of logs, so it runs off the main thread while the screen slides in.
                val log = writeLock.withLock { withContext(computeDispatcher) { repository.logs.first()[date] } } ?: DailyLog(date)
                stored = log
                _uiState.update { it.copy(log = log, isLoading = false) }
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
            repository: DailyLogRepository,
            historyRepository: HistoryRepository,
            setupRepository: SetupRepository,
            layoutRepository: LogLayoutRepository,
            today: StateFlow<LocalDate>,
            date: LocalDate,
            privacyRepository: PrivacyRepository? = null,
            contraceptionSettings: Flow<ContraceptionSettings> = flowOf(ContraceptionSettings()),
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                DailyLogViewModel(
                    repository, historyRepository, setupRepository, layoutRepository, today, date, privacyRepository,
                    contraceptionSettings = contraceptionSettings,
                )
            }
        }
    }
}
