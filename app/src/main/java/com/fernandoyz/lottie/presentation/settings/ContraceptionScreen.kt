package com.fernandoyz.lottie.presentation.settings

import com.fernandoyz.lottie.presentation.common.exposeTestTags
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import com.fernandoyz.lottie.presentation.common.LottiePrimaryButton
import com.fernandoyz.lottie.presentation.common.LottieAlertDialog
import androidx.compose.material3.TextField
import com.fernandoyz.lottie.presentation.common.LottieFieldShape
import com.fernandoyz.lottie.presentation.common.lottieFieldColors
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.RadioButton
import com.fernandoyz.lottie.presentation.common.LottieSwitch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.ContraceptiveMethod
import com.fernandoyz.lottie.domain.Reminder
import com.fernandoyz.lottie.domain.ReminderSettings
import com.fernandoyz.lottie.presentation.common.InfoButton
import com.fernandoyz.lottie.reminders.ReminderNotifier
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Stateful container: connects [ContraceptionViewModel] with the stateless [ContraceptionScreen]. */
@Composable
fun ContraceptionRoute(viewModel: ContraceptionViewModel, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.saved) { if (uiState.saved) onClose() }
    val context = LocalContext.current

    // The reminder needs the notification permission before it can be turned on (REMINDERS §2).
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.onReminderToggled(true) else viewModel.onNotificationPermissionDenied()
    }
    // Adding a method turns the reminder on by itself; without the permission it would never ring, so ask for it
    // once when the reminder step shows the switch on. A denial turns it off and says why.
    var askedOnReminderStep by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(uiState.step, uiState.reminderOn) {
        val missingPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (uiState.step == ContraceptionStep.Reminder && uiState.reminderOn && missingPermission && !askedOnReminderStep) {
            askedOnReminderStep = true
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val back = { if (!viewModel.onBack()) onClose() }
    // The system back goes to the previous step first; on the first step it leaves the screen.
    BackHandler(enabled = uiState.stepNumber > 1) { viewModel.onBack() }

    ContraceptionScreen(
        uiState = uiState,
        onBack = back,
        onMethodChosen = viewModel::onMethodChosen,
        onStartDateChosen = viewModel::onStartDateChosen,
        onPillTypeChosen = viewModel::onPillTypeChosen,
        onYearsChanged = viewModel::onYearsChanged,
        onIntervalChanged = viewModel::onIntervalChanged,
        onNext = viewModel::onNext,
        onReminderToggled = { enabled ->
            val needsPermission = enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            if (needsPermission) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) else viewModel.onReminderToggled(enabled)
        },
        onReminderTimeChanged = viewModel::onReminderTimeChanged,
        onReminderTextChanged = viewModel::onReminderTextChanged,
        onSave = viewModel::onSave,
        onRemove = viewModel::onRemove,
        modifier = modifier,
    )
}

/** home-actions S3: the method, its data and its reminder in up to 3 steps, with "Paso 1 de 3" on top. */
@Composable
fun ContraceptionScreen(
    uiState: ContraceptionUiState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onMethodChosen: (ContraceptiveMethod) -> Unit = {},
    onStartDateChosen: (LocalDate) -> Unit = {},
    onPillTypeChosen: (PillType) -> Unit = {},
    onYearsChanged: (String) -> Unit = {},
    onIntervalChanged: (String) -> Unit = {},
    onNext: () -> Unit = {},
    onReminderToggled: (Boolean) -> Unit = {},
    onReminderTimeChanged: (LocalTime) -> Unit = {},
    onReminderTextChanged: (String) -> Unit = {},
    onSave: () -> Unit = {},
    onRemove: () -> Unit = {},
) {
    var showInfo by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.contraception_title)
    Column(modifier = modifier.fillMaxSize().imePadding().testTag("contraception_screen")) {
        Row(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("contraception_back")) {
                Icon(painterResource(R.drawable.ic_solar_arrow_left_linear), contentDescription = stringResource(R.string.daily_log_back))
            }
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            InfoButton(title) { showInfo = true }
        }
        when {
            uiState.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            uiState.loadFailed -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.settings_load_error))
            }
            else -> StepContent(
                uiState, onBack, onMethodChosen, onStartDateChosen, onPillTypeChosen, onYearsChanged, onIntervalChanged,
                onNext, onReminderToggled, onReminderTimeChanged, onReminderTextChanged, onSave, onRemove,
            )
        }
    }

    if (showInfo) {
        LottieAlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text(title) },
            text = { Text(stringResource(R.string.contraception_info)) },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text(stringResource(R.string.action_close)) } },
        )
    }
}

@Composable
private fun StepContent(
    uiState: ContraceptionUiState,
    onBack: () -> Unit,
    onMethodChosen: (ContraceptiveMethod) -> Unit,
    onStartDateChosen: (LocalDate) -> Unit,
    onPillTypeChosen: (PillType) -> Unit,
    onYearsChanged: (String) -> Unit,
    onIntervalChanged: (String) -> Unit,
    onNext: () -> Unit,
    onReminderToggled: (Boolean) -> Unit,
    onReminderTimeChanged: (LocalTime) -> Unit,
    onReminderTextChanged: (String) -> Unit,
    onSave: () -> Unit,
    onRemove: () -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        // ios-wizard: one bar per step, the done and current ones in rose.
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).clearAndSetSemantics {}) {
            repeat(uiState.steps.size) { index ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(4.dp)
                        .background(
                            if (index < uiState.stepNumber) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                            RoundedCornerShape(percent = 50),
                        ),
                )
            }
        }
        Text(
            stringResource(R.string.contraception_step, uiState.stepNumber, uiState.steps.size),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("contraception_step"),
        )
        Text(
            stringResource(uiState.step.titleRes()),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp).semantics { heading() }.testTag("contraception_step_title"),
        )
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (uiState.step) {
                ContraceptionStep.Method -> {
                    MethodStep(uiState.selectedMethod, onMethodChosen)
                    if (uiState.hasStoredMethod) RemoveMethod(uiState.storedMethod, enabled = !uiState.isSaving, onRemove = onRemove)
                }
                ContraceptionStep.Data -> DataStep(uiState.form, onStartDateChosen, onPillTypeChosen, onYearsChanged, onIntervalChanged)
                ContraceptionStep.Reminder -> ReminderStep(uiState, onReminderToggled, onReminderTimeChanged, onReminderTextChanged)
            }
            if (uiState.saveFailed) ErrorLine(stringResource(R.string.settings_save_error))
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (uiState.stepNumber > 1) {
                Button(
                    onClick = onBack,
                    shape = RoundedCornerShape(percent = 50),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest, contentColor = MaterialTheme.colorScheme.onSurface),
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp).testTag("contraception_previous"),
                ) {
                    Text(stringResource(R.string.contraception_previous), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            } else {
                Spacer(Modifier.weight(1f))
            }
            LottiePrimaryButton(
                onClick = if (uiState.isLastStep) onSave else onNext,
                enabled = uiState.canGoNext,
                // One button: "Siguiente", and "Guardar" on the last step.
                modifier = Modifier.weight(1f).testTag("contraception_next"),
            ) {
                Text(
                    stringResource(if (uiState.isLastStep) R.string.settings_save else R.string.contraception_next),
                    modifier = Modifier.testTag("contraception_next_label"),
                )
            }
        }
    }
}

/** contraception-remove: a red text action under the list, confirmed in a dialog before anything is removed. */
@Composable
private fun RemoveMethod(method: ContraceptiveMethod, enabled: Boolean, onRemove: () -> Unit) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    TextButton(
        onClick = { confirm = true },
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("contraception_remove"),
    ) {
        Text(stringResource(R.string.contraception_remove), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
    }
    if (confirm) {
        LottieAlertDialog(
            onDismissRequest = { confirm = false },
            destructive = true,
            title = { Text(stringResource(R.string.contraception_remove_title, stringResource(method.labelRes()))) },
            text = { Text(stringResource(R.string.contraception_remove_body)) },
            confirmButton = {
                TextButton(onClick = { confirm = false; onRemove() }, modifier = Modifier.testTag("contraception_remove_confirm")) {
                    Text(stringResource(R.string.contraception_remove_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirm = false }, modifier = Modifier.testTag("contraception_remove_cancel")) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
            modifier = Modifier.exposeTestTags(),
        )
    }
}

/** One row per method in a grouped list, "Ninguno" last; none is selected until one is chosen when adding. */
@Composable
private fun MethodStep(selected: ContraceptiveMethod?, onMethodChosen: (ContraceptiveMethod) -> Unit) {
    // contraception-remove: "Ninguno" left the list; a saved method is removed with "Quitar método anticonceptivo".
    val methods = ContraceptiveMethod.entries.filter { it != ContraceptiveMethod.None }
    ChoiceList(methods, selected, { it.labelRes() }, { "contraception_method_${it.tagName()}" }, onMethodChosen)
}

/** Only the data the chosen method needs. */
@Composable
private fun DataStep(
    form: ContraceptionForm,
    onStartDateChosen: (LocalDate) -> Unit,
    onPillTypeChosen: (PillType) -> Unit,
    onYearsChanged: (String) -> Unit,
    onIntervalChanged: (String) -> Unit,
) {
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    if (form.needsStartDate) {
        DateRow(form.method.dateLabelRes(), form.startDate) { showDatePicker = true }
    }
    if (form.method == ContraceptiveMethod.CombinedPill) {
        Text(
            stringResource(R.string.contraception_pack_type),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.semantics { heading() },
        )
        RadioGroup(
            PillType.entries,
            selected = form.pillType,
            label = { it.labelRes() },
            tag = { "contraception_pill_${it.tagName()}" },
            onSelect = onPillTypeChosen,
        )
    }
    if (form.needsYears) {
        NumberField(
            value = form.yearsInput,
            label = R.string.contraception_years,
            suffix = R.string.contraception_years_suffix,
            error = R.string.contraception_years_error.takeIf { form.yearsError },
            tag = "contraception_years",
            onValueChange = onYearsChanged,
        )
    }
    if (form.needsInterval) {
        NumberField(
            value = form.intervalInput,
            label = R.string.contraception_interval,
            suffix = R.string.setup_cycle_suffix,
            error = R.string.contraception_interval_error.takeIf { form.intervalError },
            tag = "contraception_interval",
            onValueChange = onIntervalChanged,
        )
    }
    if (showDatePicker) {
        StartDateDialog(
            initial = form.startDate ?: LocalDate.now(),
            onConfirm = {
                showDatePicker = false
                onStartDateChosen(it)
            },
            onDismiss = { showDatePicker = false },
        )
    }
}

/** The "Anticonceptivo" reminder: on/off, its time and its text, as the reminder dialog in Settings. */
@Composable
private fun ReminderStep(
    uiState: ContraceptionUiState,
    onReminderToggled: (Boolean) -> Unit,
    onReminderTimeChanged: (LocalTime) -> Unit,
    onReminderTextChanged: (String) -> Unit,
) {
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    val timeFormat = DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = uiState.reminderOn, role = Role.Switch, onValueChange = onReminderToggled)
            .testTag("contraception_reminder")
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.reminders_enabled), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        LottieSwitch(checked = uiState.reminderOn, onCheckedChange = null)
    }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.reminders_time), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        TextButton(onClick = { showTimePicker = true }, modifier = Modifier.testTag("contraception_reminder_time")) {
            Text(uiState.reminderTime.format(timeFormat), modifier = Modifier.testTag("contraception_reminder_time_value"))
        }
    }
    TextField(
        shape = LottieFieldShape,
        colors = lottieFieldColors(),
        value = uiState.reminderText,
        onValueChange = onReminderTextChanged,
        label = { Text(stringResource(R.string.reminders_text)) },
        placeholder = { Text(stringResource(ReminderNotifier.originalTextRes(Reminder.Pill))) },
        supportingText = {
            Text(
                stringResource(R.string.reminders_text_counter, uiState.reminderText.length, ReminderSettings.MAX_TEXT_LENGTH),
                modifier = Modifier.testTag("contraception_reminder_text_counter"),
            )
        },
        modifier = Modifier.fillMaxWidth().testTag("contraception_reminder_text"),
    )
    if (uiState.notificationPermissionDenied) {
        ErrorLine(stringResource(R.string.reminders_permission_denied), Modifier.testTag("contraception_permission_denied"))
    }
    if (showTimePicker) {
        ReminderTimeDialog(
            initial = uiState.reminderTime,
            is24Hour = is24Hour,
            onConfirm = {
                showTimePicker = false
                onReminderTimeChanged(it)
            },
            onDismiss = { showTimePicker = false },
        )
    }
}

@Composable
private fun ErrorLine(text: String, modifier: Modifier = Modifier) {
    Text(text = text, color = MaterialTheme.colorScheme.error, modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite })
}

/** The method's part of its test tag: "contraception_method_combined_pill". */
private fun ContraceptiveMethod.tagName(): String = when (this) {
    ContraceptiveMethod.None -> "none"
    ContraceptiveMethod.CombinedPill -> "combined_pill"
    ContraceptiveMethod.ProgestinPill -> "progestin_pill"
    ContraceptiveMethod.Patch -> "patch"
    ContraceptiveMethod.Ring -> "ring"
    ContraceptiveMethod.MonthlyInjection -> "monthly_injection"
    ContraceptiveMethod.QuarterlyInjection -> "quarterly_injection"
    ContraceptiveMethod.Implant -> "implant"
    ContraceptiveMethod.Iud -> "iud"
    ContraceptiveMethod.Custom -> "custom"
}

/** The blister type's part of its test tag: "contraception_pill_21_7". */
private fun PillType.tagName(): String = when (this) {
    PillType.Days21Plus7 -> "21_7"
    PillType.Days24Plus4 -> "24_4"
    PillType.Continuous28 -> "28"
}

private fun ContraceptionStep.titleRes(): Int = when (this) {
    ContraceptionStep.Method -> R.string.contraception_step_method
    ContraceptionStep.Data -> R.string.contraception_step_data
    ContraceptionStep.Reminder -> R.string.contraception_step_reminder
}
