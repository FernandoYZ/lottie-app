package com.fernandoyz.lottie.presentation.settings

import com.fernandoyz.lottie.presentation.common.LottieAlertDialog
import androidx.compose.material3.TextField
import com.fernandoyz.lottie.presentation.common.LottieFieldShape
import com.fernandoyz.lottie.presentation.common.lottieFieldColors
import com.fernandoyz.lottie.presentation.common.LocalNavBarSpace
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.res.painterResource
import com.fernandoyz.lottie.reminders.ExactAlarms
import androidx.lifecycle.compose.LifecycleResumeEffect
import android.content.Intent
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.time.LocalDate
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.remember
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.fernandoyz.lottie.data.backup.BackupPasswordError
import com.fernandoyz.lottie.domain.ContraceptiveMethod
import com.fernandoyz.lottie.domain.LengthValidation
import androidx.compose.foundation.clickable
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import com.fernandoyz.lottie.presentation.common.LottieSwitch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import com.fernandoyz.lottie.presentation.common.exposeTestTags
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandoyz.lottie.presentation.common.InfoButton
import com.fernandoyz.lottie.presentation.about.AboutDialog
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.security.DeviceAuthenticator
import com.fernandoyz.lottie.domain.AppVersion
import com.fernandoyz.lottie.domain.Reminder
import com.fernandoyz.lottie.domain.ReminderSettings
import com.fernandoyz.lottie.reminders.ReminderNotifier
import com.fernandoyz.lottie.presentation.common.CycleLengthField
import com.fernandoyz.lottie.ui.theme.LottieTheme
import com.fernandoyz.lottie.updates.UpdateNotifier
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Stateful container: connects [SettingsViewModel] with the stateless [SettingsScreen]. */
@Composable
fun SettingsRoute(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
    authenticator: DeviceAuthenticator? = null,
    onDataErased: () -> Unit = {},
    onOpenContraception: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.erased) { if (uiState.erased) onDataErased() }
    val context = LocalContext.current

    // Reminder waiting for the answer to the notification permission (REMINDERS §2).
    var pendingReminder by rememberSaveable { mutableStateOf<String?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val reminder = Reminder.entries.firstOrNull { it.name == pendingReminder }
        pendingReminder = null
        if (granted && reminder != null) viewModel.onReminderToggled(reminder, true) else viewModel.onNotificationPermissionDenied()
    }

    // "Exportar copia" and "Importar copia" (SECURITY §3): the system picker needs no storage permission.
    // The view model keeps the file lambdas: the application context does not leak the Activity.
    val appContext = context.applicationContext
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        authenticator?.onSystemScreenFinished()
        if (uri == null) {
            viewModel.onExportFileCancelled()
        } else {
            viewModel.onExportFileChosen { bytes -> withContext(Dispatchers.IO) { writeBackupFile(appContext, uri, bytes) } }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        authenticator?.onSystemScreenFinished()
        if (uri != null) viewModel.onImportFileChosen { withContext(Dispatchers.IO) { readBackupFile(appContext, uri) } }
    }

    // exact-reminders: checked again on return from the system screen where the permission is granted.
    var exactAlarmsAllowed by remember { mutableStateOf(ExactAlarms.allowed(context)) }
    val alarmsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        authenticator?.onSystemScreenFinished()
        exactAlarmsAllowed = ExactAlarms.allowed(context)
    }
    LifecycleResumeEffect(Unit) {
        exactAlarmsAllowed = ExactAlarms.allowed(context)
        onPauseOrDispose {}
    }

    SettingsScreen(
        uiState = uiState,
        remindersMayBeLate = !exactAlarmsAllowed,
        onAllowExactAlarms = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val intent = Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
                authenticator?.onSystemScreenStarted()
                try {
                    alarmsLauncher.launch(intent)
                } catch (e: ActivityNotFoundException) {
                    authenticator?.onSystemScreenFinished()
                }
            }
        },
        onCycleLengthChanged = viewModel::onCycleLengthChanged,
        onSave = viewModel::onSave,
        onCancelCycleEdits = viewModel::onCancelCycleEdits,
        onReminderToggled = { reminder, enabled ->
            val needsPermission = enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            if (needsPermission) {
                pendingReminder = reminder.name
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                viewModel.onReminderToggled(reminder, enabled)
            }
        },
        onReminderTimeChanged = viewModel::onReminderTimeChanged,
        onReminderTextChanged = viewModel::onReminderTextChanged,
        // Turning the lock on needs the phone lock first; turning it off does not (SECURITY §1).
        onAppLockToggled = { enabled ->
            when {
                !enabled -> viewModel.onAppLockChanged(false)
                authenticator == null || !authenticator.isAvailable() -> viewModel.onAppLockUnavailable()
                else -> authenticator.authenticate { confirmed -> if (confirmed) viewModel.onAppLockChanged(true) }
            }
        },
        onEraseRequested = viewModel::onEraseRequested,
        onEraseConfirmed = viewModel::onEraseConfirmed,
        onEraseDismissed = viewModel::onEraseDismissed,
        onExportRequested = viewModel::onExportRequested,
        onExportPasswordsEntered = { password, confirmation ->
            if (viewModel.onExportPasswordsEntered(password, confirmation)) {
                launchPicker(authenticator, viewModel) { exportLauncher.launch("lottie-copia-${LocalDate.now()}.lottie") }
            }
        },
        onExportDismissed = viewModel::onExportDismissed,
        onImportRequested = {
            launchPicker(authenticator, viewModel) { importLauncher.launch(arrayOf("*/*")) }
        },
        onImportConfirmed = viewModel::onImportConfirmed,
        onImportDismissed = viewModel::onImportDismissed,
        onHideSexualContentChanged = viewModel::onHideSexualContentChanged,
        onPeriodLengthChanged = viewModel::onPeriodLengthChanged,
        onLutealLengthChanged = viewModel::onLutealLengthChanged,
        onOpenContraception = onOpenContraception,
        onUpdateCheckChanged = viewModel::onUpdateCheckChanged,
        onOpenUpdate = { version ->
            try {
                context.startActivity(UpdateNotifier.downloadIntent(version))
            } catch (e: ActivityNotFoundException) {
                // No browser: there is nothing to open.
            }
        },
        modifier = modifier,
    )
}

/** A copy is a few hundred KB at most; anything far bigger is not a Lottie copy and is not read into memory. */
private const val MAX_BACKUP_BYTES = 32 * 1024 * 1024

private fun readBackupFile(context: Context, uri: Uri): ByteArray {
    val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open file")
    return input.use {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val read = it.read(buffer)
            if (read < 0) break
            out.write(buffer, 0, read)
            if (out.size() > MAX_BACKUP_BYTES) throw IOException("File too large")
        }
        out.toByteArray()
    }
}

private fun writeBackupFile(context: Context, uri: Uri, bytes: ByteArray) {
    val output = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Cannot open file")
    output.use { it.write(bytes) }
}

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onCycleLengthChanged: (String) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    onReminderToggled: (Reminder, Boolean) -> Unit = { _, _ -> },
    onReminderTimeChanged: (Reminder, LocalTime) -> Unit = { _, _ -> },
    onReminderTextChanged: (Reminder, String) -> Unit = { _, _ -> },
    onAppLockToggled: (Boolean) -> Unit = {},
    onEraseRequested: () -> Unit = {},
    onEraseConfirmed: () -> Unit = {},
    onEraseDismissed: () -> Unit = {},
    onExportRequested: () -> Unit = {},
    onExportPasswordsEntered: (String, String) -> Unit = { _, _ -> },
    onExportDismissed: () -> Unit = {},
    onImportRequested: () -> Unit = {},
    onImportConfirmed: (String) -> Unit = {},
    onImportDismissed: () -> Unit = {},
    onHideSexualContentChanged: (Boolean) -> Unit = {},
    onPeriodLengthChanged: (String) -> Unit = {},
    onLutealLengthChanged: (String) -> Unit = {},
    onCancelCycleEdits: () -> Unit = {},
    remindersMayBeLate: Boolean = false,
    onAllowExactAlarms: () -> Unit = {},
    onOpenContraception: () -> Unit = {},
    onUpdateCheckChanged: (Boolean) -> Unit = {},
    onOpenUpdate: (AppVersion) -> Unit = {},
) {
    if (uiState.isLoading) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    if (uiState.loadFailed) {
        Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.settings_load_error))
        }
        return
    }

    // settings-cycle-editing: a tap outside the fields, "Guardar", "Cancelar" or "Listo" leave the field.
    val focusManager = LocalFocusManager.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .pointerInput(Unit) { detectTapGestures { focusManager.clearFocus() } }
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp + LocalNavBarSpace.current)
            .testTag("settings_screen"),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // settings-redesign: a large title, like the other tabs.
        Text(
            stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() },
        )
        // app-updates: first, because it is only here while there is something to do.
        uiState.availableUpdate?.let { version ->
            SettingsSection(title = null, icon = null) {
                SettingsRow(
                    title = stringResource(R.string.updates_available),
                    subtitle = stringResource(R.string.updates_available_detail, version.toString()),
                    icon = R.drawable.ic_solar_download_minimalistic_linear,
                    showIcon = true,
                    modifier = Modifier.clickable(role = Role.Button) { onOpenUpdate(version) }.testTag("settings_update_available"),
                    trailing = { Chevron() },
                )
            }
        }
        // settings-order: reminders are what people change most, so they come first.
        RemindersSection(uiState, remindersMayBeLate, onAllowExactAlarms, onReminderToggled, onReminderTimeChanged, onReminderTextChanged, onOpenContraception)
        SettingsSection(stringResource(R.string.settings_cycle_title), R.drawable.ic_solar_calendar_linear) {
            CycleCard(uiState, focusManager, onCycleLengthChanged, onPeriodLengthChanged, onLutealLengthChanged, onCancelCycleEdits, onSave)
        }
        PrivacySection(uiState, onAppLockToggled, onEraseRequested, onExportRequested, onImportRequested, onHideSexualContentChanged)
        // v01-readiness S9: version, privacy note and licences, last because it is rarely opened.
        var showAbout by rememberSaveable { mutableStateOf(false) }
        SettingsSection(title = null, icon = null) {
            SettingsRow(
                title = stringResource(R.string.updates_check),
                subtitle = stringResource(R.string.updates_check_hint),
                modifier = Modifier
                    .toggleable(value = uiState.updateCheckEnabled, role = Role.Switch, onValueChange = onUpdateCheckChanged)
                    .testTag("settings_update_check"),
                trailing = { LottieSwitch(checked = uiState.updateCheckEnabled, onCheckedChange = null) },
            )
            if (uiState.updateCheckSaveFailed) ErrorText(stringResource(R.string.settings_save_error), CardTextPadding)
            CardDivider()
            SettingsRow(
                title = stringResource(R.string.about_title),
                icon = R.drawable.ic_solar_info_circle_linear,
                iconTint = MaterialTheme.colorScheme.secondary,
                iconBackground = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.clickable(role = Role.Button) { showAbout = true },
                trailing = { Chevron() },
            )
        }
        if (showAbout) AboutDialog(onClose = { showAbout = false })
        EraseButton(uiState, onEraseRequested)
    }

    if (uiState.exportDialogOpen) ExportPasswordDialog(uiState.exportPasswordError, onExportPasswordsEntered, onExportDismissed)
    if (uiState.importDialogOpen) ImportDialog(uiState.importWrongPassword, uiState.backupBusy, onImportConfirmed, onImportDismissed)

    if (uiState.confirmErase) {
        LottieAlertDialog(
            onDismissRequest = onEraseDismissed,
            destructive = true,
            text = { Text(stringResource(R.string.privacy_erase_body), modifier = Modifier.testTag("erase_dialog_body")) },
            confirmButton = {
                TextButton(onClick = onEraseConfirmed, modifier = Modifier.testTag("erase_dialog_confirm")) {
                    Text(stringResource(R.string.privacy_erase_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = onEraseDismissed, modifier = Modifier.testTag("erase_dialog_cancel")) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
            modifier = Modifier.exposeTestTags(),
        )
    }
}

@Composable
private fun Chevron() {
    Icon(
        painterResource(R.drawable.ic_solar_alt_arrow_right_linear),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(20.dp),
    )
}

/** "Ciclo": the three lengths and their save buttons, inside the section card. */
@Composable
private fun CycleCard(
    uiState: SettingsUiState,
    focusManager: FocusManager,
    onCycleLengthChanged: (String) -> Unit,
    onPeriodLengthChanged: (String) -> Unit,
    onLutealLengthChanged: (String) -> Unit,
    onCancelCycleEdits: () -> Unit,
    onSave: () -> Unit,
) {
    // settings-cycle-rows: each length is a row with the value in use; tapping it opens its field in a dialog.
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    var info by rememberSaveable { mutableStateOf<Int?>(null) }
    LengthRow(R.string.setup_cycle_label, uiState.cycleLengthInput, uiState.learnedCycleLengthDays, "settings_cycle_row") { editing = R.string.setup_cycle_label }
    CardDivider()
    LengthRow(R.string.settings_period_label, uiState.periodLengthInput, uiState.learnedPeriodDays, "settings_period_row") { editing = R.string.settings_period_label }
    CardDivider()
    LengthRow(R.string.settings_luteal_label, uiState.lutealLengthInput, DEFAULT_LUTEAL_DAYS, "settings_luteal_row") { editing = R.string.settings_luteal_label }
    if (uiState.isSaved) {
        Text(
            text = stringResource(R.string.settings_saved),
            color = MaterialTheme.colorScheme.primary,
            modifier = CardTextPadding.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
    if (uiState.saveFailed) ErrorText(stringResource(R.string.settings_save_error), CardTextPadding)

    editing?.let { label ->
        val close = { focusManager.clearFocus(); editing = null }
        LottieAlertDialog(
            onDismissRequest = { close(); onCancelCycleEdits() },
            title = { Text(stringResource(label)) },
            text = {
                when (label) {
                    R.string.setup_cycle_label -> CycleLengthField(
                        input = uiState.cycleLengthInput,
                        error = uiState.cycleLengthError,
                        showWarning = uiState.showReferenceRangeWarning,
                        onValueChange = onCycleLengthChanged,
                        placeholder = uiState.learnedCycleLengthDays.toString(),
                        valueInUse = autoValue(uiState.learnedCycleLengthDays),
                        onInfo = { info = label },
                    )
                    // PREDICTIONS §6: same behaviour as the cycle length, empty is calculated.
                    R.string.settings_period_label -> LengthField(
                        input = uiState.periodLengthInput,
                        label = label,
                        tag = "settings_period_length",
                        placeholder = uiState.learnedPeriodDays.toString(),
                        valueInUse = autoValue(uiState.learnedPeriodDays),
                        error = uiState.periodLengthError,
                        rangeError = R.string.settings_period_error_range,
                        onValueChange = onPeriodLengthChanged,
                        onInfo = { info = label },
                    )
                    else -> LengthField(
                        input = uiState.lutealLengthInput,
                        label = label,
                        tag = "settings_luteal_length",
                        placeholder = DEFAULT_LUTEAL_DAYS.toString(),
                        valueInUse = autoValue(DEFAULT_LUTEAL_DAYS),
                        error = uiState.lutealLengthError,
                        rangeError = R.string.settings_luteal_error_range,
                        onValueChange = onLutealLengthChanged,
                        onInfo = { info = label },
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { close(); if (uiState.hasUnsavedChanges) onSave() },
                    enabled = uiState.canSave || !uiState.hasUnsavedChanges,
                    modifier = Modifier.testTag("settings_cycle_save"),
                ) { Text(stringResource(R.string.settings_save)) }
            },
            dismissButton = {
                TextButton(onClick = { close(); onCancelCycleEdits() }) { Text(stringResource(R.string.action_cancel)) }
            },
            modifier = Modifier.exposeTestTags(),
        )
    }

    // settings-day-detail S1: the explanations open from ⓘ.
    info?.let { label ->
        val body = when (label) {
            R.string.setup_cycle_label -> stringResource(R.string.setup_cycle_hint) + "\n\n" + if (uiState.learnedIsDefault) {
                pluralStringResource(R.plurals.settings_cycle_learned_default, uiState.learnedCycleLengthDays, uiState.learnedCycleLengthDays)
            } else {
                stringResource(R.string.settings_cycle_empty_learned)
            }
            R.string.settings_period_label -> stringResource(R.string.settings_period_hint)
            else -> stringResource(R.string.settings_luteal_hint)
        }
        LottieAlertDialog(
            onDismissRequest = { info = null },
            title = { Text(stringResource(label)) },
            text = { Text(body) },
            confirmButton = { TextButton(onClick = { info = null }) { Text(stringResource(R.string.action_close)) } },
        )
    }
}

/** One length: its name, whether Lottie calculates it or you set it, the value in use and a chevron. */
@Composable
private fun LengthRow(@StringRes label: Int, input: String, autoDays: Int, tag: String, onClick: () -> Unit) {
    val manual = input.toIntOrNull()
    val days = manual ?: autoDays
    SettingsRow(
        title = stringResource(label),
        subtitle = stringResource(if (manual != null) R.string.settings_value_manual else R.string.settings_value_auto),
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick).testTag(tag),
        trailing = {
            Text(pluralStringResource(R.plurals.history_days, days, days), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Chevron()
        },
    )
}

/** "Privacidad" (SECURITY §1-§2). */
@Composable
private fun PrivacySection(
    uiState: SettingsUiState,
    onAppLockToggled: (Boolean) -> Unit,
    onEraseRequested: () -> Unit,
    onExportRequested: () -> Unit,
    onImportRequested: () -> Unit,
    onHideSexualContentChanged: (Boolean) -> Unit,
) {
    var showHideSexualInfo by rememberSaveable { mutableStateOf(false) }
    SettingsSection(stringResource(R.string.privacy_title), R.drawable.ic_solar_shield_check_linear) {
        SettingsRow(
            title = stringResource(R.string.privacy_app_lock),
            icon = R.drawable.ic_solar_lock_keyhole_linear,
            modifier = Modifier.toggleable(value = uiState.appLockEnabled, role = Role.Switch, onValueChange = onAppLockToggled),
            trailing = { LottieSwitch(checked = uiState.appLockEnabled, onCheckedChange = null) },
        )
        if (uiState.appLockUnavailable) ErrorText(stringResource(R.string.privacy_app_lock_unavailable), CardTextPadding)
        if (uiState.appLockSaveFailed) ErrorText(stringResource(R.string.settings_save_error), CardTextPadding)
        CardDivider()
        // SECURITY §5.
        val hideSexual = stringResource(R.string.privacy_hide_sexual)
        SettingsRow(
            title = hideSexual,
            icon = R.drawable.ic_solar_eye_closed_linear,
            modifier = Modifier
                .toggleable(value = uiState.hideSexualContent, role = Role.Switch, onValueChange = onHideSexualContentChanged)
                .testTag("settings_hide_sexual"),
            trailing = {
                // settings-order: the reassurance sits behind ⓘ.
                InfoButton(hideSexual) { showHideSexualInfo = true }
                LottieSwitch(checked = uiState.hideSexualContent, onCheckedChange = null)
            },
        )
        if (uiState.hideSexualContentSaveFailed) ErrorText(stringResource(R.string.settings_save_error), CardTextPadding)
    }
    if (showHideSexualInfo) {
        LottieAlertDialog(
            onDismissRequest = { showHideSexualInfo = false },
            text = { Text(stringResource(R.string.privacy_hide_sexual_hint)) },
            confirmButton = { TextButton(onClick = { showHideSexualInfo = false }) { Text(stringResource(R.string.action_close)) } },
        )
    }

    // SECURITY §3. settings-order: list rows instead of a stack of outlined buttons.
    SettingsSection(stringResource(R.string.backup_title), R.drawable.ic_solar_upload_minimalistic_linear) {
        // v01-readiness S7: there is no cloud backup, so the export is the only way to keep the data.
        Text(
            text = stringResource(R.string.privacy_local_only),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
        )
        ActionRow(
            stringResource(R.string.backup_export),
            R.drawable.ic_solar_upload_minimalistic_linear,
            tag = "settings_export",
            enabled = !uiState.backupBusy,
            onClick = onExportRequested,
        )
        CardDivider()
        ActionRow(
            stringResource(R.string.backup_import),
            R.drawable.ic_solar_download_minimalistic_linear,
            tag = "settings_import",
            enabled = !uiState.backupBusy,
            onClick = onImportRequested,
        )
        if (uiState.backupBusy) LinearProgressIndicator(modifier = CardTextPadding.fillMaxWidth())
        val backupMessage = CardTextPadding.testTag("settings_backup_message")
        when (uiState.backupMessage) {
            BackupMessage.Exported -> InfoText(stringResource(R.string.backup_exported), backupMessage)
            BackupMessage.Imported -> InfoText(stringResource(R.string.backup_imported), backupMessage)
            BackupMessage.FileError -> ErrorText(stringResource(R.string.backup_file_error), backupMessage)
            null -> Unit
        }
    }

}

/** settings-redesign: the erase action last, as plain red text. */
@Composable
private fun EraseButton(uiState: SettingsUiState, onEraseRequested: () -> Unit) {
    // SECURITY §2: the erase action apart from everything else; settings-redesign: plain red text, no card.
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        TextButton(
            onClick = onEraseRequested,
            enabled = !uiState.isErasing,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_erase"),
        ) {
            Text(stringResource(R.string.privacy_erase), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        if (uiState.eraseFailed) ErrorText(stringResource(R.string.privacy_erase_error), CardTextPadding)
    }
}

/** A full width tappable row with its icon badge, like a list item. [danger] paints it in the error colour. */
@Composable
private fun ActionRow(text: String, @DrawableRes icon: Int, tag: String, enabled: Boolean, danger: Boolean = false, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    SettingsRow(
        title = text,
        icon = icon,
        titleColor = if (danger) colors.error else Color.Unspecified,
        iconTint = if (danger) colors.error else colors.onSurface,
        showIcon = true,
        modifier = Modifier
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .testTag(tag),
    )
}

private const val DISABLED_ALPHA = 0.38f

/** Order of the rows in Settings: the cycle reminders first, the daily ones last. */
private val reminderRows = listOf(
    Reminder.PeriodSoon,
    Reminder.PeriodStart,
    Reminder.PeriodEnd,
    Reminder.FertileWindow,
    Reminder.DailyLog,
)

/** One row with its switch per reminder; tapping the row opens its detail (REMINDERS §6.1). */
@Composable
private fun RemindersSection(
    uiState: SettingsUiState,
    remindersMayBeLate: Boolean,
    onAllowExactAlarms: () -> Unit,
    onReminderToggled: (Reminder, Boolean) -> Unit,
    onReminderTimeChanged: (Reminder, LocalTime) -> Unit,
    onReminderTextChanged: (Reminder, String) -> Unit,
    onOpenContraception: () -> Unit,
) {
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    val timeFormat = DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a")

    SettingsSection(stringResource(R.string.reminders_title), R.drawable.ic_solar_bell_linear) {
        reminderRows.forEach { reminder ->
            val checked = reminder in uiState.reminders.enabled
            val label = stringResource(reminder.labelRes())
            SettingsRow(
                title = label,
                // settings-order: an off reminder keeps its time, dimmed, so it is clear it will not ring.
                subtitle = uiState.reminders.timeOf(reminder).format(timeFormat),
                subtitleModifier = Modifier.alpha(if (checked) 1f else DISABLED_ALPHA),
                modifier = Modifier.clickable(onClickLabel = stringResource(R.string.reminders_open_detail)) { detail = reminder.name },
                trailing = {
                    // v01-readiness S13: TalkBack says which reminder the switch turns on, not only "interruptor".
                    LottieSwitch(
                        checked = checked,
                        onCheckedChange = { onReminderToggled(reminder, it) },
                        modifier = Modifier.semantics { contentDescription = label },
                    )
                },
            )
            CardDivider(inset = false)
        }
        // home-actions S3: the method, its data and the "Anticonceptivo" reminder in one row; its screen edits all three.
        val pillTime = uiState.reminders.timeOf(Reminder.Pill).format(timeFormat).takeIf { Reminder.Pill in uiState.reminders.enabled }
        ContraceptionRow(uiState.contraception, pillTime, onOpenContraception)
        // The reminder is on but nothing tells it when to ring: say how to fix it.
        if (Reminder.Pill in uiState.reminders.enabled && uiState.contraception.method == ContraceptiveMethod.None) {
            ErrorText(stringResource(R.string.contraception_choose_method_hint), CardTextPadding)
        }

        // exact-reminders: without the alarms permission Android may hold a reminder back for hours.
        if (remindersMayBeLate && uiState.reminders.enabled.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = CardTextPadding) {
                Text(
                    stringResource(R.string.reminders_may_be_late),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onAllowExactAlarms) { Text(stringResource(R.string.reminders_allow_alarms)) }
            }
        }
        if (uiState.notificationPermissionDenied) ErrorText(stringResource(R.string.reminders_permission_denied), CardTextPadding)
        if (uiState.reminderSaveFailed) ErrorText(stringResource(R.string.settings_save_error), CardTextPadding)
    }

    Reminder.entries.firstOrNull { it.name == detail }?.let { reminder ->
        ReminderDetailDialog(
            reminder = reminder,
            uiState = uiState,
            is24Hour = is24Hour,
            timeFormat = timeFormat,
            onToggled = { onReminderToggled(reminder, it) },
            onTimeChanged = { onReminderTimeChanged(reminder, it) },
            onClose = { text ->
                detail = null
                if (ReminderSettings.cleanText(text) != uiState.reminders.textOf(reminder)) onReminderTextChanged(reminder, text)
            },
        )
    }
}

/** Switch, time and text of one reminder. The switch and time apply at once; the text when closing. */
@Composable
private fun ReminderDetailDialog(
    reminder: Reminder,
    uiState: SettingsUiState,
    is24Hour: Boolean,
    timeFormat: DateTimeFormatter,
    onToggled: (Boolean) -> Unit,
    onTimeChanged: (LocalTime) -> Unit,
    onClose: (String) -> Unit,
) {
    var text by rememberSaveable(reminder) { mutableStateOf(uiState.reminders.textOf(reminder).orEmpty()) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    val checked = reminder in uiState.reminders.enabled
    val time = uiState.reminders.timeOf(reminder)

    LottieAlertDialog(
        onDismissRequest = { onClose(text) },
        title = { Text(stringResource(reminder.labelRes())) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(value = checked, role = Role.Switch, onValueChange = onToggled)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.reminders_enabled), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    LottieSwitch(checked = checked, onCheckedChange = null)
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.reminders_time), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = { showTimePicker = true }) { Text(time.format(timeFormat)) }
                }
                TextField(
                    shape = LottieFieldShape,
                    colors = lottieFieldColors(),
                    value = text,
                    onValueChange = { text = it.take(ReminderSettings.MAX_TEXT_LENGTH) },
                    label = { Text(stringResource(R.string.reminders_text)) },
                    placeholder = { Text(stringResource(ReminderNotifier.originalTextRes(reminder))) },
                    supportingText = {
                        Text(stringResource(R.string.reminders_text_counter, text.length, ReminderSettings.MAX_TEXT_LENGTH))
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onClose(text) }) { Text(stringResource(R.string.action_close)) } },
    )

    if (showTimePicker) {
        ReminderTimeDialog(
            initial = time,
            is24Hour = is24Hour,
            onConfirm = {
                showTimePicker = false
                onTimeChanged(it)
            },
            onDismiss = { showTimePicker = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReminderTimeDialog(initial: LocalTime, is24Hour: Boolean, onConfirm: (LocalTime) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = is24Hour)
    LottieAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reminders_time_dialog_title)) },
        text = { TimePicker(state = state) },
        wide = true,
        confirmButton = {
            TextButton(onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) }, modifier = Modifier.testTag("reminder_time_save")) {
                Text(stringResource(R.string.settings_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("reminder_time_cancel")) { Text(stringResource(R.string.action_cancel)) }
        },
        modifier = Modifier.exposeTestTags(),
    )
}

@Composable
private fun ErrorText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.error,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@StringRes
private fun Reminder.labelRes(): Int = when (this) {
    Reminder.PeriodSoon -> R.string.reminders_period_soon
    Reminder.FertileWindow -> R.string.reminders_fertile_window
    Reminder.DailyLog -> R.string.reminders_daily_log
    Reminder.PeriodStart -> R.string.reminders_period_start
    Reminder.PeriodEnd -> R.string.reminders_period_end
    Reminder.Pill -> R.string.reminders_pill
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    LottieTheme {
        SettingsScreen(
            uiState = SettingsUiState(isLoading = false, learnedCycleLengthDays = 29, learnedIsDefault = false, cycleLengthInput = "31"),
            onCycleLengthChanged = {},
            onSave = {},
        )
    }
}

@Composable
private fun InfoText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** Passwords are kept only in this dialog's memory, never in saved state. */
@Composable
private fun PasswordField(value: String, @StringRes label: Int, tag: String, onValueChange: (String) -> Unit) {
    TextField(
        shape = LottieFieldShape,
        colors = lottieFieldColors(),
        value = value,
        onValueChange = onValueChange,
        label = { Text(stringResource(label)) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth().testTag(tag),
    )
}

/** "Exportar copia" (SECURITY §3): the password twice and the warning that it cannot be recovered. */
@Composable
private fun ExportPasswordDialog(error: BackupPasswordError?, onConfirm: (String, String) -> Unit, onDismiss: () -> Unit) {
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    LottieAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_export)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PasswordField(password, R.string.backup_password, tag = "export_password") { password = it }
                PasswordField(confirmation, R.string.backup_password_repeat, tag = "export_password_repeat") { confirmation = it }
                val errorModifier = Modifier.testTag("export_password_error")
                when (error) {
                    BackupPasswordError.TooShort -> ErrorText(stringResource(R.string.backup_password_too_short), errorModifier)
                    BackupPasswordError.Mismatch -> ErrorText(stringResource(R.string.backup_password_mismatch), errorModifier)
                    null -> Unit
                }
                Text(stringResource(R.string.backup_export_warning), style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(password, confirmation) }, modifier = Modifier.testTag("export_dialog_continue")) {
                Text(stringResource(R.string.backup_continue))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("export_dialog_cancel")) { Text(stringResource(R.string.action_cancel)) }
        },
        modifier = Modifier.exposeTestTags(),
    )
}

/** "Importar copia": the copy's password and the warning that current data is replaced. */
@Composable
private fun ImportDialog(wrongPassword: Boolean, busy: Boolean, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var password by remember { mutableStateOf("") }
    LottieAlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.backup_import)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.backup_import_warning), style = MaterialTheme.typography.bodyMedium)
                PasswordField(password, R.string.backup_password, tag = "import_password") { password = it }
                if (wrongPassword) ErrorText(stringResource(R.string.backup_wrong_password), Modifier.testTag("import_wrong_password"))
                if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(password) }, enabled = !busy, modifier = Modifier.testTag("import_dialog_confirm")) {
                Text(stringResource(R.string.backup_import_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy, modifier = Modifier.testTag("import_dialog_cancel")) {
                Text(stringResource(R.string.action_cancel))
            }
        },
        modifier = Modifier.exposeTestTags(),
    )
}

/** Opens the system file picker; a phone without one gets the file error instead of a crash. */
private fun launchPicker(authenticator: DeviceAuthenticator?, viewModel: SettingsViewModel, launch: () -> Unit) {
    authenticator?.onSystemScreenStarted()
    try {
        launch()
    } catch (e: ActivityNotFoundException) {
        authenticator?.onSystemScreenFinished()
        viewModel.onFilePickerFailed()
    }
}

/** The luteal phase is not learned: 14 days unless set (PREDICTIONS §6). */
private const val DEFAULT_LUTEAL_DAYS = 14

@Composable
private fun autoValue(days: Int): String = pluralStringResource(R.plurals.settings_auto_value, days, days)

/** Manual menstruation or luteal length (PREDICTIONS §6): the value in use is always shown below it. */
@Composable
private fun LengthField(
    input: String,
    @StringRes label: Int,
    tag: String,
    placeholder: String,
    valueInUse: String,
    error: LengthValidation?,
    @StringRes rangeError: Int,
    onValueChange: (String) -> Unit,
    onInfo: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val message = when (error) {
        LengthValidation.NotAWholeNumber -> stringResource(R.string.setup_cycle_error_not_number)
        LengthValidation.OutOfRange -> stringResource(rangeError)
        LengthValidation.NotShorterThanCycle -> stringResource(R.string.settings_period_error_cycle)
        is LengthValidation.Valid, null -> null
    }
    TextField(
        shape = LottieFieldShape,
        colors = lottieFieldColors(),
        value = input,
        onValueChange = onValueChange,
        label = { Text(stringResource(label)) },
        placeholder = { Text(placeholder) },
        suffix = { Text(stringResource(R.string.setup_cycle_suffix)) },
        supportingText = {
            Text(listOfNotNull(message, valueInUse).joinToString("\n"), modifier = Modifier.testTag("${tag}_support"))
        },
        trailingIcon = { InfoButton(stringResource(label), onInfo) },
        isError = message != null,
        singleLine = true,
        // "Listo" closes the keyboard and leaves the field (settings-cycle-editing).
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        modifier = Modifier.fillMaxWidth().testTag(tag),
    )
}
