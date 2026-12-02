package com.fernandoyz.lottie.presentation.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.ContraceptionSettings
import com.fernandoyz.lottie.domain.ContraceptiveMethod
import com.fernandoyz.lottie.presentation.common.InfoButton
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** contraception S1: "Método anticonceptivo" and the current choice in one short line; tapping opens the picker. */
@Composable
internal fun ContraceptionRow(settings: ContraceptionSettings, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = stringResource(R.string.contraception_open), role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp),
    ) {
        Text(stringResource(R.string.contraception_title), style = MaterialTheme.typography.bodyLarge)
        Text(
            text = contraceptionSummary(settings),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** "Pastilla combinada · 21+7", "Implante · 5 años", "Personalizado · cada 30 días" or just the method. */
@Composable
internal fun contraceptionSummary(settings: ContraceptionSettings): String {
    val method = stringResource(settings.method.labelRes())
    return when (settings.method) {
        ContraceptiveMethod.CombinedPill ->
            stringResource(R.string.contraception_summary, method, stringResource(PillType.of(settings.pillActiveDays, settings.pillBreakDays).labelRes()))
        ContraceptiveMethod.Implant, ContraceptiveMethod.Iud -> settings.durationYears
            ?.let { pluralStringResource(R.plurals.contraception_summary_years, it, method, it) } ?: method
        ContraceptiveMethod.Custom -> settings.customIntervalDays
            ?.let { pluralStringResource(R.plurals.contraception_summary_interval, it, method, it) } ?: method
        else -> method
    }
}

/** The method as radio buttons and, below, only the data that method needs. "Guardar" waits for valid data. */
@Composable
internal fun ContraceptionDialog(initial: ContraceptionSettings, onSave: (ContraceptionForm) -> Unit, onDismiss: () -> Unit) {
    val start = ContraceptionForm.from(initial)
    var method by rememberSaveable { mutableStateOf(start.method) }
    var startEpochDay by rememberSaveable { mutableStateOf(start.startDate?.toEpochDay()) }
    var pillType by rememberSaveable { mutableStateOf(start.pillType) }
    var years by rememberSaveable { mutableStateOf(start.yearsInput) }
    var interval by rememberSaveable { mutableStateOf(start.intervalInput) }
    var showInfo by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    val form = ContraceptionForm(method, startEpochDay?.let(LocalDate::ofEpochDay), pillType, years, interval)

    val title = stringResource(R.string.contraception_title)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, modifier = Modifier.weight(1f).semantics { heading() })
                InfoButton(title) { showInfo = true }
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RadioGroup(ContraceptiveMethod.entries, selected = method, label = { it.labelRes() }) { method = it }
                if (form.needsStartDate) {
                    DateRow(method.dateLabelRes(), form.startDate) { showDatePicker = true }
                }
                if (method == ContraceptiveMethod.CombinedPill) {
                    Text(
                        stringResource(R.string.contraception_pack_type),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.semantics { heading() },
                    )
                    RadioGroup(PillType.entries, selected = pillType, label = { it.labelRes() }) { pillType = it }
                }
                if (form.needsYears) {
                    NumberField(
                        value = years,
                        label = R.string.contraception_years,
                        suffix = R.string.contraception_years_suffix,
                        error = R.string.contraception_years_error.takeIf { form.yearsError },
                    ) { years = it }
                }
                if (form.needsInterval) {
                    NumberField(
                        value = interval,
                        label = R.string.contraception_interval,
                        suffix = R.string.setup_cycle_suffix,
                        error = R.string.contraception_interval_error.takeIf { form.intervalError },
                    ) { interval = it }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(form) }, enabled = form.toSettings() != null) { Text(stringResource(R.string.settings_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )

    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text(title) },
            text = { Text(stringResource(R.string.contraception_info)) },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text(stringResource(R.string.action_close)) } },
        )
    }
    if (showDatePicker) {
        StartDateDialog(
            initial = form.startDate ?: LocalDate.now(),
            onConfirm = {
                startEpochDay = it.toEpochDay()
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
        )
    }
}

@Composable
private fun <T> RadioGroup(options: List<T>, selected: T, label: (T) -> Int, onSelect: (T) -> Unit) {
    Column(Modifier.selectableGroup()) {
        options.forEach { option ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(selected = option == selected, role = Role.RadioButton, onClick = { onSelect(option) })
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = option == selected, onClick = null)
                Text(stringResource(label(option)), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 12.dp))
            }
        }
    }
}

/** The label and the chosen date (or "Elegir fecha") read as one button by TalkBack. */
@Composable
private fun DateRow(@StringRes label: Int, date: LocalDate?, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp),
    ) {
        Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
        Text(
            text = date?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)) ?: stringResource(R.string.contraception_choose_date),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun NumberField(value: String, @StringRes label: Int, @StringRes suffix: Int, @StringRes error: Int?, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it.take(MAX_NUMBER_LENGTH)) },
        label = { Text(stringResource(label)) },
        suffix = { Text(stringResource(suffix)) },
        supportingText = error?.let { { Text(stringResource(it)) } },
        isError = error != null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth(),
    )
}

private const val MAX_NUMBER_LENGTH = 3

private const val MILLIS_PER_DAY = 86_400_000L

/** The Material date picker works in UTC milliseconds; the day is kept as a [LocalDate]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StartDateDialog(initial: LocalDate, onConfirm: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initial.toEpochDay() * MILLIS_PER_DAY)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { state.selectedDateMillis?.let { onConfirm(LocalDate.ofEpochDay(Math.floorDiv(it, MILLIS_PER_DAY))) } },
                enabled = state.selectedDateMillis != null,
            ) { Text(stringResource(R.string.contraception_date_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    ) {
        DatePicker(state = state)
    }
}

@StringRes
internal fun ContraceptiveMethod.labelRes(): Int = when (this) {
    ContraceptiveMethod.None -> R.string.contraception_none
    ContraceptiveMethod.CombinedPill -> R.string.contraception_combined_pill
    ContraceptiveMethod.ProgestinPill -> R.string.contraception_progestin_pill
    ContraceptiveMethod.Patch -> R.string.contraception_patch
    ContraceptiveMethod.Ring -> R.string.contraception_ring
    ContraceptiveMethod.MonthlyInjection -> R.string.contraception_monthly_injection
    ContraceptiveMethod.QuarterlyInjection -> R.string.contraception_quarterly_injection
    ContraceptiveMethod.Implant -> R.string.contraception_implant
    ContraceptiveMethod.Iud -> R.string.contraception_iud
    ContraceptiveMethod.Custom -> R.string.contraception_custom
}

@StringRes
private fun ContraceptiveMethod.dateLabelRes(): Int = when (this) {
    ContraceptiveMethod.CombinedPill -> R.string.contraception_pack_start
    ContraceptiveMethod.Patch -> R.string.contraception_first_patch
    ContraceptiveMethod.Ring -> R.string.contraception_ring_inserted
    ContraceptiveMethod.MonthlyInjection, ContraceptiveMethod.QuarterlyInjection -> R.string.contraception_last_injection
    ContraceptiveMethod.Implant, ContraceptiveMethod.Iud -> R.string.contraception_placement
    else -> R.string.contraception_start_day
}

@StringRes
private fun PillType.labelRes(): Int = when (this) {
    PillType.Days21Plus7 -> R.string.contraception_pill_21_7
    PillType.Days24Plus4 -> R.string.contraception_pill_24_4
    PillType.Continuous28 -> R.string.contraception_pill_28
}
