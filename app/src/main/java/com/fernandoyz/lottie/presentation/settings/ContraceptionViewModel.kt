package com.fernandoyz.lottie.presentation.settings

import com.fernandoyz.lottie.domain.ContraceptionSettings
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.fernandoyz.lottie.data.contraception.ContraceptionRepository
import com.fernandoyz.lottie.data.reminders.ReminderRepository
import com.fernandoyz.lottie.domain.ContraceptiveMethod
import com.fernandoyz.lottie.domain.Reminder
import com.fernandoyz.lottie.domain.ReminderSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

/** The steps of the contraception screen (home-actions S3). */
enum class ContraceptionStep { Method, Data, Reminder }

data class ContraceptionUiState(
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val step: ContraceptionStep = ContraceptionStep.Method,
    val form: ContraceptionForm = ContraceptionForm(),
    /** Opened with no method and none chosen yet: no card is selected and "Siguiente" waits (home-actions S3). */
    val awaitingMethod: Boolean = false,
    /** contraception-remove: a method is saved, so "Quitar método anticonceptivo" is offered. */
    val hasStoredMethod: Boolean = false,
    /** The saved method, named in the remove confirmation. */
    val storedMethod: ContraceptiveMethod = ContraceptiveMethod.None,
    /** The "Anticonceptivo" reminder (Reminder.Pill). */
    val reminderOn: Boolean = false,
    val reminderTime: LocalTime = ReminderSettings.DEFAULT_TIME,
    /** The custom text as typed; empty means the original text (REMINDERS §6.1). */
    val reminderText: String = "",
    val notificationPermissionDenied: Boolean = false,
    val isSaving: Boolean = false,
    val saveFailed: Boolean = false,
    /** Everything was written: the screen closes. */
    val saved: Boolean = false,
) {
    /** The selected card, or null while [awaitingMethod]. */
    val selectedMethod: ContraceptiveMethod? = form.method.takeUnless { awaitingMethod }

    /** "Ninguno" only needs step 1; a method without data (the minipill) skips "Datos"; before a choice, 3 steps. */
    val steps: List<ContraceptionStep> = when {
        awaitingMethod -> ContraceptionStep.entries.toList()
        form.method == ContraceptiveMethod.None -> listOf(ContraceptionStep.Method)
        form.needsData -> ContraceptionStep.entries.toList()
        else -> listOf(ContraceptionStep.Method, ContraceptionStep.Reminder)
    }

    /** 1-based, for "Paso 1 de 3". */
    val stepNumber: Int = steps.indexOf(step) + 1

    val isLastStep: Boolean = step == steps.last()

    /** "Siguiente" (or "Guardar" on the last step) waits for a method and the data it needs. */
    val canGoNext: Boolean = !isLoading && !isSaving && !awaitingMethod &&
        (step != ContraceptionStep.Data || form.toSettings() != null)
}

private val ContraceptionForm.needsData: Boolean
    get() = needsStartDate || needsYears || needsInterval || method == ContraceptiveMethod.CombinedPill

/**
 * home-actions S3: the contraceptive method, its data and its reminder in 3 steps. Nothing is written until
 * "Guardar"; then the reminders are rescheduled because the Pill reminder follows the method.
 */
class ContraceptionViewModel(
    private val contraceptionRepository: ContraceptionRepository,
    private val reminderRepository: ReminderRepository,
    /** Called with the saved settings, to reschedule the reminders. */
    private val onRemindersChanged: (ReminderSettings) -> Unit,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ContraceptionUiState())
    val uiState: StateFlow<ContraceptionUiState> = _uiState.asStateFlow()

    /** True when the screen opened without a method: choosing one adds it rather than modifying it. */
    private var adding = false

    /** The user changed the reminder switch, so choosing a method no longer turns it on. */
    private var reminderTouched = false

    init {
        viewModelScope.launch {
            try {
                val settings = contraceptionRepository.settings.first()
                val reminders = reminderRepository.settings.first()
                adding = settings.method == ContraceptiveMethod.None
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        form = ContraceptionForm.from(settings),
                        awaitingMethod = adding,
                        hasStoredMethod = !adding,
                        storedMethod = settings.method,
                        reminderOn = Reminder.Pill in reminders.enabled,
                        reminderTime = reminders.timeOf(Reminder.Pill),
                        reminderText = reminders.textOf(Reminder.Pill).orEmpty(),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Do not log the exception: it may reference personal data.
                _uiState.update { it.copy(isLoading = false, loadFailed = true) }
            }
        }
    }

    /** Adding a method turns its reminder on at the stored time, until the user changes the switch. */
    fun onMethodChosen(method: ContraceptiveMethod) = _uiState.update {
        val turnReminderOn = adding && !reminderTouched && method != ContraceptiveMethod.None
        it.copy(
            form = it.form.copy(method = method),
            awaitingMethod = false,
            reminderOn = it.reminderOn || turnReminderOn,
            saveFailed = false,
        )
    }

    fun onStartDateChosen(date: LocalDate) = updateForm { it.copy(startDate = date) }

    fun onPillTypeChosen(type: PillType) = updateForm { it.copy(pillType = type) }

    fun onYearsChanged(input: String) = updateForm { it.copy(yearsInput = input) }

    fun onIntervalChanged(input: String) = updateForm { it.copy(intervalInput = input) }

    fun onNext() = _uiState.update { state ->
        if (!state.canGoNext || state.isLastStep) state else state.copy(step = state.steps[state.stepNumber])
    }

    /** Goes to the previous step; false on the first one, so the screen closes. */
    fun onBack(): Boolean {
        val state = _uiState.value
        if (state.stepNumber <= 1) return false
        _uiState.update { it.copy(step = state.steps[state.stepNumber - 2], saveFailed = false) }
        return true
    }

    fun onReminderToggled(enabled: Boolean) {
        reminderTouched = true
        _uiState.update { it.copy(reminderOn = enabled, notificationPermissionDenied = false) }
    }

    fun onReminderTimeChanged(time: LocalTime) = _uiState.update { it.copy(reminderTime = time) }

    /** Keeps at most [ReminderSettings.MAX_TEXT_LENGTH] characters, as the reminder text in Settings. */
    fun onReminderTextChanged(text: String) =
        _uiState.update { it.copy(reminderText = text.take(ReminderSettings.MAX_TEXT_LENGTH)) }

    /** The switch stays off and the reason is shown (REMINDERS §2). */
    fun onNotificationPermissionDenied() {
        reminderTouched = true
        _uiState.update { it.copy(reminderOn = false, notificationPermissionDenied = true) }
    }

    /** Writes the method and the Pill reminder; "Ninguno" removes the method and turns the reminder off. */
    fun onSave() {
        val state = _uiState.value
        if (!state.isLastStep || !state.canGoNext) return
        val settings = state.form.toSettings() ?: return
        val hasMethod = settings.method != ContraceptiveMethod.None
        _uiState.update { it.copy(isSaving = true, saveFailed = false) }
        viewModelScope.launch {
            try {
                contraceptionRepository.save(settings)
                reminderRepository.setEnabled(Reminder.Pill, hasMethod && state.reminderOn)
                if (hasMethod) {
                    reminderRepository.setTime(Reminder.Pill, state.reminderTime)
                    reminderRepository.setText(Reminder.Pill, state.reminderText)
                }
                onRemindersChanged(reminderRepository.settings.first())
                _uiState.update { it.copy(isSaving = false, saved = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Do not log the exception: it may reference personal data.
                _uiState.update { it.copy(isSaving = false, saveFailed = true) }
            }
        }
    }

    /** contraception-remove: removes the saved method and turns its reminder off, as saving "Ninguno" does. */
    fun onRemove() {
        val state = _uiState.value
        if (!state.hasStoredMethod || state.isSaving) return
        _uiState.update { it.copy(isSaving = true, saveFailed = false) }
        viewModelScope.launch {
            try {
                contraceptionRepository.save(ContraceptionSettings())
                reminderRepository.setEnabled(Reminder.Pill, false)
                onRemindersChanged(reminderRepository.settings.first())
                _uiState.update { it.copy(isSaving = false, saved = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Do not log the exception: it may reference personal data.
                _uiState.update { it.copy(isSaving = false, saveFailed = true) }
            }
        }
    }

    private fun updateForm(change: (ContraceptionForm) -> ContraceptionForm) =
        _uiState.update { it.copy(form = change(it.form), saveFailed = false) }

    companion object {
        fun factory(
            contraceptionRepository: ContraceptionRepository,
            reminderRepository: ReminderRepository,
            onRemindersChanged: (ReminderSettings) -> Unit,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { ContraceptionViewModel(contraceptionRepository, reminderRepository, onRemindersChanged) }
        }
    }
}
