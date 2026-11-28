package com.fernandoyz.lottie.presentation.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.security.DeviceAuthenticator
import com.fernandoyz.lottie.domain.Reminder
import com.fernandoyz.lottie.domain.ReminderSettings
import com.fernandoyz.lottie.reminders.ReminderNotifier
import com.fernandoyz.lottie.presentation.common.CycleLengthField
import com.fernandoyz.lottie.ui.theme.LottieTheme
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Stateful container: connects [SettingsViewModel] with the stateless [SettingsScreen]. */
@Composable
fun SettingsRoute(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
    authenticator: DeviceAuthenticator? = null,
    onDataErased: () -> Unit = {},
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

    SettingsScreen(
        uiState = uiState,
        onCycleLengthChanged = viewModel::onCycleLengthChanged,
        onSave = viewModel::onSave,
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
        modifier = modifier,
    )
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(text = stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium)
        Text(text = stringResource(R.string.settings_cycle_explanation), style = MaterialTheme.typography.bodyMedium)
        Text(
            text = if (uiState.learnedIsDefault) {
                pluralStringResource(R.plurals.settings_cycle_learned_default, uiState.learnedCycleLengthDays, uiState.learnedCycleLengthDays)
            } else {
                pluralStringResource(R.plurals.settings_cycle_learned, uiState.learnedCycleLengthDays, uiState.learnedCycleLengthDays)
            },
            style = MaterialTheme.typography.bodyMedium,
        )

        CycleLengthField(
            input = uiState.cycleLengthInput,
            error = uiState.cycleLengthError,
            showWarning = uiState.showReferenceRangeWarning,
            onValueChange = onCycleLengthChanged,
        )

        if (uiState.isSaved) {
            Text(
                text = stringResource(R.string.settings_saved),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        if (uiState.saveFailed) ErrorText(stringResource(R.string.settings_save_error))

        Button(onClick = onSave, enabled = uiState.canSave, modifier = Modifier.fillMaxWidth()) {
            if (uiState.isSaving) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Text(stringResource(R.string.settings_save))
            }
        }

        HorizontalDivider()
        RemindersSection(uiState, onReminderToggled, onReminderTimeChanged, onReminderTextChanged)
        HorizontalDivider()
        PrivacySection(uiState, onAppLockToggled, onEraseRequested)
    }

    if (uiState.confirmErase) {
        AlertDialog(
            onDismissRequest = onEraseDismissed,
            text = { Text(stringResource(R.string.privacy_erase_body)) },
            confirmButton = {
                TextButton(onClick = onEraseConfirmed) {
                    Text(stringResource(R.string.privacy_erase_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = onEraseDismissed) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

/** "Privacidad" (SECURITY §1-§2). */
@Composable
private fun PrivacySection(uiState: SettingsUiState, onAppLockToggled: (Boolean) -> Unit, onEraseRequested: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.privacy_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = uiState.appLockEnabled, role = Role.Switch, onValueChange = onAppLockToggled)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.privacy_app_lock), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Switch(checked = uiState.appLockEnabled, onCheckedChange = null)
        }
        if (uiState.appLockUnavailable) ErrorText(stringResource(R.string.privacy_app_lock_unavailable))
        if (uiState.appLockSaveFailed) ErrorText(stringResource(R.string.settings_save_error))
        // SECURITY §2.
        OutlinedButton(onClick = onEraseRequested, enabled = !uiState.isErasing, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.privacy_erase), color = MaterialTheme.colorScheme.error)
        }
        if (uiState.eraseFailed) ErrorText(stringResource(R.string.privacy_erase_error))
    }
}

/** Order of the rows in Settings: the cycle reminders first, the daily ones last. */
private val reminderRows = listOf(
    Reminder.PeriodSoon,
    Reminder.PeriodStart,
    Reminder.PeriodEnd,
    Reminder.FertileWindow,
    Reminder.DailyLog,
    Reminder.Pill,
)

/** One row with its switch per reminder; tapping the row opens its detail (REMINDERS §6.1). */
@Composable
private fun RemindersSection(
    uiState: SettingsUiState,
    onReminderToggled: (Reminder, Boolean) -> Unit,
    onReminderTimeChanged: (Reminder, LocalTime) -> Unit,
    onReminderTextChanged: (Reminder, String) -> Unit,
) {
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    val timeFormat = DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a")

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.reminders_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        reminderRows.forEach { reminder ->
            val checked = reminder in uiState.reminders.enabled
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = stringResource(R.string.reminders_open_detail)) { detail = reminder.name }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(reminder.labelRes()), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = uiState.reminders.timeOf(reminder).format(timeFormat),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = checked, onCheckedChange = { onReminderToggled(reminder, it) })
            }
        }

        if (uiState.notificationPermissionDenied) ErrorText(stringResource(R.string.reminders_permission_denied))
        if (uiState.reminderSaveFailed) ErrorText(stringResource(R.string.settings_save_error))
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

    AlertDialog(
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
                    Switch(checked = checked, onCheckedChange = null)
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.reminders_time), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = { showTimePicker = true }) { Text(time.format(timeFormat)) }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(ReminderSettings.MAX_TEXT_LENGTH) },
                    label = { Text(stringResource(R.string.reminders_text)) },
                    placeholder = { Text(stringResource(ReminderNotifier.originalTextRes(reminder))) },
                    supportingText = {
                        Text(stringResource(R.string.reminders_text_counter, text.length, ReminderSettings.MAX_TEXT_LENGTH))
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(stringResource(R.string.reminders_text_hint), style = MaterialTheme.typography.bodySmall)
                if (uiState.notificationPermissionDenied) ErrorText(stringResource(R.string.reminders_permission_denied))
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
private fun ReminderTimeDialog(initial: LocalTime, is24Hour: Boolean, onConfirm: (LocalTime) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = is24Hour)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reminders_time_dialog_title)) },
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) }) { Text(stringResource(R.string.settings_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun ErrorText(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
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
