package com.fernandoyz.lottie.presentation.common

import androidx.compose.material3.TextField
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.LocalFocusManager
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.CycleLengthValidation

/** Usual cycle length input with STAGE_1 §3 errors and reference range warning. Used by setup and settings. */
@Composable
fun CycleLengthField(
    input: String,
    error: CycleLengthValidation?,
    showWarning: Boolean,
    onValueChange: (String) -> Unit,
    placeholder: String? = null,
    /** The value in use, always shown below the field (settings-day-detail S1). */
    valueInUse: String? = null,
    /** When set, the definition leaves the field and opens from an ⓘ button instead (Settings). */
    onInfo: (() -> Unit)? = null,
) {
    val focusManager = LocalFocusManager.current
    // Error or warning first; the hint that defines cycle length is always kept below it.
    val message = when (error) {
        CycleLengthValidation.Empty -> stringResource(R.string.setup_cycle_error_empty)
        CycleLengthValidation.NotAWholeNumber -> stringResource(R.string.setup_cycle_error_not_number)
        CycleLengthValidation.OutOfRange -> stringResource(R.string.setup_cycle_error_out_of_range)
        is CycleLengthValidation.NotLongerThanBleeding -> pluralStringResource(
            R.plurals.setup_cycle_error_not_longer_than_bleeding,
            error.bleedingDays,
            error.bleedingDays,
        )
        is CycleLengthValidation.Valid, null ->
            if (showWarning) stringResource(R.string.setup_cycle_warning_reference) else null
    }
    val hint = if (onInfo == null) stringResource(R.string.setup_cycle_hint) else null
    val supportingText = listOfNotNull(message, valueInUse, hint).joinToString("\n")
    val label = stringResource(R.string.setup_cycle_label)

    TextField(

        shape = LottieFieldShape,

        colors = lottieFieldColors(),
        value = input,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        suffix = { Text(stringResource(R.string.setup_cycle_suffix)) },
        supportingText = { Text(supportingText) },
        trailingIcon = onInfo?.let { open -> { InfoButton(label, open) } },
        isError = error != null,
        singleLine = true,
        // "Listo" closes the keyboard and leaves the field (settings-cycle-editing).
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** ⓘ next to a field: opens the explanation that used to sit below it (settings-day-detail S1). */
@Composable
fun InfoButton(label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(painterResource(R.drawable.ic_solar_info_circle_linear), contentDescription = stringResource(R.string.settings_info_action, label))
    }
}
