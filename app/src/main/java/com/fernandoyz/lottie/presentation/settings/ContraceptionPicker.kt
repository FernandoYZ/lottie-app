package com.fernandoyz.lottie.presentation.settings

import androidx.compose.material3.Surface
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import com.fernandoyz.lottie.presentation.common.PickerDialogShape
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.TextField
import com.fernandoyz.lottie.presentation.common.LottieFieldShape
import com.fernandoyz.lottie.presentation.common.lottieFieldColors
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.ContraceptionSettings
import com.fernandoyz.lottie.domain.ContraceptiveMethod
import com.fernandoyz.lottie.presentation.common.exposeTestTags
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * home-actions S3: "Anticonceptivo" with "Añadir" when there is no method, or the method, its data and the
 * reminder time ("Pastilla combinada · 21+7 · 9:00") and "Modificar". Tapping opens the contraception screen.
 * [reminderTime] is null when the reminder is off.
 */
@Composable
internal fun ContraceptionRow(settings: ContraceptionSettings, reminderTime: String?, onClick: () -> Unit) {
    val hasMethod = settings.method != ContraceptiveMethod.None
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = stringResource(R.string.contraception_open), role = Role.Button, onClick = onClick)
            .testTag("settings_contraception")
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.reminders_pill), style = MaterialTheme.typography.bodyLarge)
            val summary = contraceptionSummary(settings)
            Text(
                text = when {
                    !hasMethod -> stringResource(R.string.contraception_add)
                    reminderTime != null -> stringResource(R.string.contraception_summary, summary, reminderTime)
                    else -> summary
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("settings_contraception_summary"),
            )
        }
        if (hasMethod) {
            Text(
                stringResource(R.string.contraception_modify),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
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

@Composable
internal fun <T> RadioGroup(options: List<T>, selected: T, label: (T) -> Int, tag: (T) -> String, onSelect: (T) -> Unit) {
    ChoiceList(options, selected, label, tag, onSelect)
}

/**
 * ios-lists: one choice from a list, as an iOS grouped list. A white card with a row per option split by
 * thin lines, and a rose check on the chosen one. Each row is a radio button for TalkBack.
 */
@Composable
internal fun <T> ChoiceList(options: List<T>, selected: T?, label: (T) -> Int, tag: (T) -> String, onSelect: (T) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(16.dp), color = colors.surfaceContainerLowest, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.selectableGroup()) {
            options.forEachIndexed { index, option ->
                if (index > 0) HorizontalDivider(modifier = Modifier.padding(start = 16.dp), color = colors.outlineVariant.copy(alpha = 0.6f))
                val isSelected = option == selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(option) })
                        .testTag(tag(option))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(label(option)),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.weight(1f),
                    )
                    if (isSelected) {
                        Icon(painterResource(R.drawable.ic_solar_check_circle_bold), contentDescription = null, tint = colors.primary, modifier = Modifier.size(24.dp))
                    }
                }
            }
        }
    }
}

/** The label and the chosen date (or "Elegir fecha") read as one button by TalkBack. */
@Composable
internal fun DateRow(@StringRes label: Int, date: LocalDate?, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("contraception_date")
            .padding(vertical = 8.dp),
    ) {
        Text(stringResource(label), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("contraception_date_label"))
        Text(
            text = date?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)) ?: stringResource(R.string.contraception_choose_date),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.testTag("contraception_date_value"),
        )
    }
}

@Composable
internal fun NumberField(
    value: String,
    @StringRes label: Int,
    @StringRes suffix: Int,
    @StringRes error: Int?,
    tag: String,
    onValueChange: (String) -> Unit,
) {
    TextField(
        shape = LottieFieldShape,
        colors = lottieFieldColors(),
        value = value,
        onValueChange = { onValueChange(it.take(MAX_NUMBER_LENGTH)) },
        label = { Text(stringResource(label)) },
        suffix = { Text(stringResource(suffix)) },
        supportingText = error?.let { { Text(stringResource(it), modifier = Modifier.testTag("${tag}_error")) } },
        isError = error != null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth().testTag(tag),
    )
}

private const val MAX_NUMBER_LENGTH = 3

private const val MILLIS_PER_DAY = 86_400_000L

/**
 * The Material date picker works in UTC milliseconds; the day is kept as a [LocalDate].
 * Material's own DatePickerDialog is always 360 dp wide and is cropped on narrower screens, so this
 * dialog draws the same card and [StartDateCard] shrinks it to fit.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StartDateDialog(initial: LocalDate, onConfirm: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    BasicAlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        // A dialog is its own window: it repeats the setting that exposes the tags.
        modifier = Modifier.wrapContentHeight().exposeTestTags(),
    ) {
        StartDateCard(initial, onConfirm, onDismiss)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StartDateCard(initial: LocalDate, onConfirm: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initial.toEpochDay() * MILLIS_PER_DAY)
    val containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    BoxWithConstraints(contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val scale = (maxWidth / DATE_CARD_WIDTH).coerceAtMost(1f)
        CompositionLocalProvider(LocalDensity provides Density(density.density * scale, density.fontScale)) {
            Surface(
                shape = PickerDialogShape,
                color = containerColor,
                modifier = Modifier.requiredWidth(DATE_CARD_WIDTH).heightIn(max = DATE_CARD_MAX_HEIGHT).testTag("contraception_date_card"),
            ) {
                Column {
                    // The calendar gives way first, so the buttons stay in view on short screens.
                    Box(Modifier.weight(1f, fill = false)) {
                        DatePicker(state = state, colors = DatePickerDefaults.colors(containerColor = containerColor))
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.align(Alignment.End).padding(bottom = 8.dp, end = 6.dp),
                    ) {
                        TextButton(onClick = onDismiss, modifier = Modifier.testTag("contraception_date_cancel")) {
                            Text(stringResource(R.string.action_cancel))
                        }
                        TextButton(
                            onClick = { state.selectedDateMillis?.let { onConfirm(LocalDate.ofEpochDay(Math.floorDiv(it, MILLIS_PER_DAY))) } },
                            enabled = state.selectedDateMillis != null,
                            modifier = Modifier.testTag("contraception_date_ok"),
                        ) { Text(stringResource(R.string.contraception_date_ok)) }
                    }
                }
            }
        }
    }
}

/** The size of Material's date picker dialog; the calendar inside does not go narrower. */
private val DATE_CARD_WIDTH = 360.dp
private val DATE_CARD_MAX_HEIGHT = 568.dp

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
internal fun ContraceptiveMethod.dateLabelRes(): Int = when (this) {
    ContraceptiveMethod.CombinedPill -> R.string.contraception_pack_start
    ContraceptiveMethod.Patch -> R.string.contraception_first_patch
    ContraceptiveMethod.Ring -> R.string.contraception_ring_inserted
    ContraceptiveMethod.MonthlyInjection, ContraceptiveMethod.QuarterlyInjection -> R.string.contraception_last_injection
    ContraceptiveMethod.Implant, ContraceptiveMethod.Iud -> R.string.contraception_placement
    else -> R.string.contraception_start_day
}

@StringRes
internal fun PillType.labelRes(): Int = when (this) {
    PillType.Days21Plus7 -> R.string.contraception_pill_21_7
    PillType.Days24Plus4 -> R.string.contraception_pill_24_4
    PillType.Continuous28 -> R.string.contraception_pill_28
}
