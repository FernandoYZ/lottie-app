package com.fernandoyz.lottie.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.fernandoyz.lottie.data.history.HistoryRepository
import com.fernandoyz.lottie.data.backup.BackupCodec
import com.fernandoyz.lottie.data.backup.BackupFormatException
import com.fernandoyz.lottie.data.backup.BackupPasswordError
import com.fernandoyz.lottie.data.backup.BackupService
import com.fernandoyz.lottie.data.privacy.DataEraser
import com.fernandoyz.lottie.data.privacy.PrivacyRepository
import com.fernandoyz.lottie.data.repository.SetupRepository
import com.fernandoyz.lottie.data.reminders.ReminderRepository
import com.fernandoyz.lottie.data.contraception.ContraceptionRepository
import com.fernandoyz.lottie.data.updates.UpdateRepository
import com.fernandoyz.lottie.domain.AppVersion
import com.fernandoyz.lottie.domain.ContraceptionSettings
import com.fernandoyz.lottie.domain.Reminder
import com.fernandoyz.lottie.domain.ReminderSettings
import com.fernandoyz.lottie.domain.CycleLengthValidation
import com.fernandoyz.lottie.domain.LengthValidation
import com.fernandoyz.lottie.domain.validateLutealLength
import com.fernandoyz.lottie.domain.validatePeriodLength
import java.time.LocalDate
import com.fernandoyz.lottie.domain.CycleStatistics
import com.fernandoyz.lottie.domain.SetupValidation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalTime

data class SettingsUiState(
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    /** Saved manual cycle length; null means it is learned from the history (STAGE_4 §3). */
    val savedManualDays: Int? = null,
    /** Cycle length used when there is no manual value: history mean, or 28 by default. */
    val learnedCycleLengthDays: Int = CycleStatistics.DEFAULT_CYCLE_LENGTH_DAYS,
    val learnedIsDefault: Boolean = true,
    /** Longest recorded menstruation; the cycle length must be greater (approved 2026-11-20). */
    val longestBleedingDays: Int? = null,
    val cycleLengthInput: String = "",
    /** Manual menstruation and luteal lengths (PREDICTIONS §6); empty means calculated. */
    val periodLengthInput: String = "",
    val lutealLengthInput: String = "",
    val savedPeriodDays: Int? = null,
    val savedLutealDays: Int? = null,
    /** Menstruation length used when the field is empty: history mean, or 6. */
    val learnedPeriodDays: Int = CycleStatistics.DEFAULT_PERIOD_LENGTH_DAYS,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    val saveFailed: Boolean = false,
    /** Each reminder's switch, time and text (REMINDERS §6). */
    val reminders: ReminderSettings = ReminderSettings(),
    val reminderSaveFailed: Boolean = false,
    val notificationPermissionDenied: Boolean = false,
    /** "Bloquear Lottie" (SECURITY §1). */
    val appLockEnabled: Boolean = false,
    /** The phone has no screen lock, so the switch cannot be turned on. */
    val appLockUnavailable: Boolean = false,
    val appLockSaveFailed: Boolean = false,
    /** "Ocultar contenido sexual" (SECURITY §5). */
    val hideSexualContent: Boolean = false,
    val hideSexualContentSaveFailed: Boolean = false,
    /** "Borrar todos los datos" (SECURITY §2). */
    val confirmErase: Boolean = false,
    val isErasing: Boolean = false,
    val eraseFailed: Boolean = false,
    /** Everything was erased: the app restarts at the welcome screen. */
    val erased: Boolean = false,
    /** "Exportar copia" and "Importar copia" (SECURITY §3). */
    val exportDialogOpen: Boolean = false,
    val exportPasswordError: BackupPasswordError? = null,
    val importDialogOpen: Boolean = false,
    val importWrongPassword: Boolean = false,
    val backupBusy: Boolean = false,
    val backupMessage: BackupMessage? = null,
    /** contraception S1: the method and its data, shown in one line under the reminders; edited in its own screen. */
    val contraception: ContraceptionSettings = ContraceptionSettings(),
    /** app-updates: the monthly check, and the newer version it found, if any. */
    val updateCheckEnabled: Boolean = true,
    val updateCheckSaveFailed: Boolean = false,
    val availableUpdate: AppVersion? = null,
) {
    /** Null when the field is empty: the cycle length is learned automatically. */
    private val validation: CycleLengthValidation? =
        if (cycleLengthInput.isBlank()) null else SetupValidation.validateCycleLength(cycleLengthInput, longestBleedingDays)

    val cycleLengthError: CycleLengthValidation? = validation.takeIf { !isLoading && it !is CycleLengthValidation.Valid }

    val showReferenceRangeWarning: Boolean =
        (validation as? CycleLengthValidation.Valid)?.outsideReferenceRange == true

    internal val newManualDays: Int? = (validation as? CycleLengthValidation.Valid)?.days

    private val cycleInUse: Int = newManualDays ?: learnedCycleLengthDays

    private val periodValidation: LengthValidation? =
        if (periodLengthInput.isBlank()) null else SetupValidation.validatePeriodLength(periodLengthInput, cycleInUse)

    private val lutealValidation: LengthValidation? =
        if (lutealLengthInput.isBlank()) null else SetupValidation.validateLutealLength(lutealLengthInput)

    val periodLengthError: LengthValidation? = periodValidation.takeIf { !isLoading && it !is LengthValidation.Valid }

    val lutealLengthError: LengthValidation? = lutealValidation.takeIf { !isLoading && it !is LengthValidation.Valid }

    internal val newPeriodDays: Int? = (periodValidation as? LengthValidation.Valid)?.days

    internal val newLutealDays: Int? = (lutealValidation as? LengthValidation.Valid)?.days

    /** Some field differs from what is saved, invalid text included: "Cancelar" puts the saved values back. */
    val hasUnsavedChanges: Boolean = !isLoading && (
        cycleLengthInput.trim() != savedManualDays?.toString().orEmpty() ||
            periodLengthInput.trim() != savedPeriodDays?.toString().orEmpty() ||
            lutealLengthInput.trim() != savedLutealDays?.toString().orEmpty()
        )

    // "Guardar" saves the three fields (PREDICTIONS §6.1).
    val canSave: Boolean = cycleLengthError == null && periodLengthError == null && lutealLengthError == null &&
        (newManualDays != savedManualDays || newPeriodDays != savedPeriodDays || newLutealDays != savedLutealDays) &&
        !isLoading && !isSaving && !isSaved
}

/** Optional manual cycle length used by the estimate instead of the learned one (STAGE_4 §3). */
class SettingsViewModel(
    private val repository: SetupRepository,
    private val historyRepository: HistoryRepository,
    private val reminderRepository: ReminderRepository,
    private val privacyRepository: PrivacyRepository,
    private val dataEraser: DataEraser,
    /** Called with the saved settings after every reminder change, to reschedule the daily check. */
    private val onRemindersChanged: (ReminderSettings) -> Unit,
    private val backup: BackupService? = null,
    private val contraceptionRepository: ContraceptionRepository? = null,
    private val updates: UpdateRepository? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                privacyRepository.hideSexualContent.collect { hide -> _uiState.update { it.copy(hideSexualContent = hide) } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(hideSexualContentSaveFailed = true) }
            }
        }
        viewModelScope.launch {
            try {
                privacyRepository.appLockEnabled.collect { enabled -> _uiState.update { it.copy(appLockEnabled = enabled) } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(appLockSaveFailed = true) }
            }
        }
        viewModelScope.launch {
            try {
                reminderRepository.settings.collect { settings -> _uiState.update { it.copy(reminders = settings) } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, loadFailed = true) }
            }
        }
        updates?.let { updates ->
            viewModelScope.launch {
                try {
                    combine(updates.enabled, updates.available, ::Pair).collect { (enabled, available) ->
                        _uiState.update { it.copy(updateCheckEnabled = enabled, availableUpdate = available) }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _uiState.update { it.copy(updateCheckSaveFailed = true) }
                }
            }
        }
        contraceptionRepository?.let { contraception ->
            viewModelScope.launch {
                try {
                    contraception.settings.collect { settings -> _uiState.update { it.copy(contraception = settings) } }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _uiState.update { it.copy(isLoading = false, loadFailed = true) }
                }
            }
        }
        viewModelScope.launch {
            try {
                val manual = repository.manualCycleLengthDays.first()
                val stored = repository.predictionAdjustments.first()
                _uiState.update {
                    it.copy(
                        savedManualDays = manual,
                        cycleLengthInput = manual?.toString().orEmpty(),
                        savedPeriodDays = stored.periodDays,
                        periodLengthInput = stored.periodDays?.toString().orEmpty(),
                        savedLutealDays = stored.lutealDays,
                        lutealLengthInput = stored.lutealDays?.toString().orEmpty(),
                    )
                }
                // As a tab the screen stays alive: the learned value follows the history.
                // Excluded cycles are left out, as in the estimate and the History means (PREDICTIONS §5).
                combine(historyRepository.records, repository.predictionAdjustments, ::Pair).collect { (records, adjustments) ->
                    val learned = CycleStatistics.averageCycleLengthDays(records, adjustments.excludedRecordIds)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            learnedCycleLengthDays = learned ?: CycleStatistics.DEFAULT_CYCLE_LENGTH_DAYS,
                            learnedIsDefault = learned == null,
                            longestBleedingDays = records.mapNotNull { r -> r.durationDays }.maxOrNull(),
                            learnedPeriodDays = CycleStatistics.periodLengthDays(records, LocalDate.now(), adjustments.excludedRecordIds),
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, loadFailed = true) }
            }
        }
    }

    fun onCycleLengthChanged(input: String) {
        _uiState.update { it.copy(cycleLengthInput = input, saveFailed = false, isSaved = false) }
    }

    fun onPeriodLengthChanged(input: String) {
        _uiState.update { it.copy(periodLengthInput = input, saveFailed = false, isSaved = false) }
    }

    fun onLutealLengthChanged(input: String) {
        _uiState.update { it.copy(lutealLengthInput = input, saveFailed = false, isSaved = false) }
    }

    fun onCancelCycleEdits() = _uiState.update {
        it.copy(
            cycleLengthInput = it.savedManualDays?.toString().orEmpty(),
            periodLengthInput = it.savedPeriodDays?.toString().orEmpty(),
            lutealLengthInput = it.savedLutealDays?.toString().orEmpty(),
            saveFailed = false,
        )
    }

    fun onSave() {
        val current = _uiState.value
        if (!current.canSave) return
        val days = current.newManualDays
        val period = current.newPeriodDays
        val luteal = current.newLutealDays

        _uiState.update { it.copy(isSaving = true, saveFailed = false) }
        viewModelScope.launch {
            try {
                repository.setManualCycleLength(days)
                repository.setManualPeriodLengths(period, luteal)
                _uiState.update {
                    it.copy(isSaving = false, isSaved = true, savedManualDays = days, savedPeriodDays = period, savedLutealDays = luteal)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Do not log the exception: it may reference personal data.
                _uiState.update { it.copy(isSaving = false, saveFailed = true) }
            }
        }
    }

    fun onReminderToggled(reminder: Reminder, enabled: Boolean) {
        _uiState.update { it.copy(notificationPermissionDenied = false) }
        saveReminders { reminderRepository.setEnabled(reminder, enabled) }
    }

    fun onReminderTimeChanged(reminder: Reminder, time: LocalTime) = saveReminders { reminderRepository.setTime(reminder, time) }

    /** At most 100 characters; empty goes back to the original text (REMINDERS §6.1). */
    fun onReminderTextChanged(reminder: Reminder, text: String) = saveReminders { reminderRepository.setText(reminder, text) }

    /** app-updates: off, Lottie never connects. */
    fun onUpdateCheckChanged(enabled: Boolean) {
        _uiState.update { it.copy(updateCheckSaveFailed = false) }
        viewModelScope.launch {
            try {
                updates?.setEnabled(enabled)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(updateCheckSaveFailed = true) }
            }
        }
    }

    /** The switch stays off and the reason is shown (REMINDERS §2). */
    fun onNotificationPermissionDenied() {
        _uiState.update { it.copy(notificationPermissionDenied = true) }
    }

    /** Called after the phone lock was confirmed when turning it on, or directly when turning it off. */
    fun onAppLockChanged(enabled: Boolean) {
        _uiState.update { it.copy(appLockEnabled = enabled, appLockUnavailable = false, appLockSaveFailed = false) }
        viewModelScope.launch {
            try {
                privacyRepository.setAppLockEnabled(enabled)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(appLockEnabled = !enabled, appLockSaveFailed = true) }
            }
        }
    }

    fun onHideSexualContentChanged(hide: Boolean) {
        _uiState.update { it.copy(hideSexualContent = hide, hideSexualContentSaveFailed = false) }
        viewModelScope.launch {
            try {
                privacyRepository.setHideSexualContent(hide)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(hideSexualContent = !hide, hideSexualContentSaveFailed = true) }
            }
        }
    }

    fun onAppLockUnavailable() = _uiState.update { it.copy(appLockUnavailable = true) }

    fun onEraseRequested() = _uiState.update { it.copy(confirmErase = true, eraseFailed = false) }

    fun onEraseDismissed() = _uiState.update { it.copy(confirmErase = false) }

    fun onEraseConfirmed() {
        if (_uiState.value.isErasing) return
        _uiState.update { it.copy(confirmErase = false, isErasing = true, eraseFailed = false) }
        viewModelScope.launch {
            try {
                dataEraser.eraseAll()
                _uiState.update { it.copy(isErasing = false, erased = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Do not log the exception: it may reference personal data.
                _uiState.update { it.copy(isErasing = false, eraseFailed = true) }
            }
        }
    }

    // "Exportar copia" (SECURITY §3): passwords first, then the file picker. The password lives only in memory
    // until the copy is written, and is wiped afterwards; it never reaches the UI state.
    private var exportPassword: CharArray? = null

    fun onExportRequested() = _uiState.update { it.copy(exportDialogOpen = true, exportPasswordError = null, backupMessage = null) }

    fun onExportDismissed() = _uiState.update { it.copy(exportDialogOpen = false, exportPasswordError = null) }

    /** True when the passwords are valid and the screen should ask where to save the file. */
    fun onExportPasswordsEntered(password: String, confirmation: String): Boolean {
        val error = BackupCodec.checkPassword(password, confirmation)
        _uiState.update { it.copy(exportPasswordError = error, exportDialogOpen = error != null) }
        if (error == null) exportPassword = password.toCharArray()
        return error == null
    }

    fun onExportFileCancelled() = forgetExportPassword()

    /** The phone has no app to pick or create files. */
    fun onFilePickerFailed() {
        forgetExportPassword()
        importFile = null
        _uiState.update { it.copy(backupMessage = BackupMessage.FileError) }
    }

    /** [write] stores the bytes in the file the user chose. */
    fun onExportFileChosen(write: suspend (ByteArray) -> Unit) {
        val service = backup ?: return
        val password = exportPassword ?: return
        exportPassword = null
        runBackup {
            try {
                write(service.export(password))
                BackupMessage.Exported
            } finally {
                password.fill('\u0000')
            }
        }
    }

    private fun forgetExportPassword() {
        exportPassword?.fill('\u0000')
        exportPassword = null
    }

    // "Importar copia": the file first, then its password and the warning.
    private var importFile: (suspend () -> ByteArray)? = null

    /** [read] returns the bytes of the file the user picked. */
    fun onImportFileChosen(read: suspend () -> ByteArray) {
        importFile = read
        _uiState.update { it.copy(importDialogOpen = true, importWrongPassword = false, backupMessage = null) }
    }

    fun onImportDismissed() {
        importFile = null
        _uiState.update { it.copy(importDialogOpen = false, importWrongPassword = false) }
    }

    fun onImportConfirmed(password: String) {
        val service = backup ?: return
        val read = importFile ?: return
        val chars = password.toCharArray()
        runBackup {
            try {
                service.import(read(), chars)
                importFile = null
                BackupMessage.Imported
            } catch (e: BackupFormatException) {
                _uiState.update { it.copy(importWrongPassword = true) }
                null
            } finally {
                chars.fill('\u0000')
            }
        }
    }

    /** Runs one export or import; any other failure is a file that could not be read or written. */
    private fun runBackup(block: suspend () -> BackupMessage?) {
        if (_uiState.value.backupBusy) return
        _uiState.update { it.copy(backupBusy = true, importWrongPassword = false, backupMessage = null) }
        viewModelScope.launch {
            try {
                val message = block()
                _uiState.update {
                    it.copy(
                        backupBusy = false,
                        backupMessage = message,
                        importDialogOpen = if (message == BackupMessage.Imported) false else it.importDialogOpen,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Do not log the exception: it may reference personal data.
                _uiState.update { it.copy(backupBusy = false, backupMessage = BackupMessage.FileError) }
            }
        }
    }

    private fun saveReminders(write: suspend () -> Unit) {
        _uiState.update { it.copy(reminderSaveFailed = false) }
        viewModelScope.launch {
            try {
                write()
                onRemindersChanged(reminderRepository.settings.first())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Do not log the exception: it may reference personal data.
                _uiState.update { it.copy(reminderSaveFailed = true) }
            }
        }
    }

    companion object {
        fun factory(
            repository: SetupRepository,
            historyRepository: HistoryRepository,
            reminderRepository: ReminderRepository,
            privacyRepository: PrivacyRepository,
            dataEraser: DataEraser,
            onRemindersChanged: (ReminderSettings) -> Unit,
            backup: BackupService? = null,
            contraceptionRepository: ContraceptionRepository? = null,
            updates: UpdateRepository? = null,
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { SettingsViewModel(repository, historyRepository, reminderRepository, privacyRepository, dataEraser, onRemindersChanged, backup, contraceptionRepository, updates) }
            }
    }
}

/** Result shown under "Privacidad" after an export or import. */
enum class BackupMessage { Exported, Imported, FileError }
