package com.fernandoyz.lottie.presentation.dailylog

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.LogCategory
import com.fernandoyz.lottie.domain.LogLayout

/**
 * "Modificar categorías" (DAILY_LOG §9): the visible cards with "Subir", "Bajar" and "Quitar", the
 * hidden ones with "Agregar". "Listo" saves, "Cancelar" and back discard.
 */
@Composable
fun LogCategoriesEditor(
    draft: LogLayout,
    confirmReset: Boolean,
    saveFailed: Boolean,
    onChange: ((LogLayout) -> LogLayout) -> Unit,
    onDone: () -> Unit,
    onCancel: () -> Unit,
    onResetRequested: () -> Unit,
    onResetConfirmed: () -> Unit,
    onResetDismissed: () -> Unit,
    modifier: Modifier = Modifier,
    /** Shown in place with "Oculta por privacidad", so the order is kept (SECURITY §5). */
    hiddenByPrivacy: Set<LogCategory> = emptySet(),
    /** contraception S3: without a method the card is listed with a note, since the log leaves it out. */
    hasContraceptiveMethod: Boolean = true,
) {
    BackHandler(onBack = onCancel)
    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.log_categories_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
            GroupTitle(R.string.log_categories_visible)
            draft.visible.forEachIndexed { index, category ->
                CategoryRow(category, note = rowNote(category, hiddenByPrivacy, hasContraceptiveMethod)) {
                    IconButton(onClick = { onChange { it.moveUp(category) } }, enabled = index > 0) {
                        Icon(Icons.Filled.KeyboardArrowUp, contentDescription = stringResource(R.string.log_categories_move_up, label(category)))
                    }
                    IconButton(onClick = { onChange { it.moveDown(category) } }, enabled = index < draft.visible.lastIndex) {
                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(R.string.log_categories_move_down, label(category)))
                    }
                    // The last visible card cannot be removed (DAILY_LOG §9.2).
                    IconButton(onClick = { onChange { it.hide(category) } }, enabled = draft.visible.size > 1) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.log_categories_hide, label(category)))
                    }
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            GroupTitle(R.string.log_categories_hidden)
            if (draft.hidden.isEmpty()) {
                Text(
                    stringResource(R.string.log_categories_none_hidden),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            draft.hidden.forEach { category ->
                CategoryRow(category) {
                    IconButton(onClick = { onChange { it.show(category) } }) {
                        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.log_categories_show, label(category)))
                    }
                }
            }
            TextButton(onClick = onResetRequested, modifier = Modifier.padding(top = 8.dp)) {
                Text(stringResource(R.string.log_categories_reset))
            }
            if (saveFailed) Text(stringResource(R.string.daily_log_write_error), color = MaterialTheme.colorScheme.error)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.action_cancel)) }
            Button(onClick = onDone, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.log_categories_done)) }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = onResetDismissed,
            text = { Text(stringResource(R.string.log_categories_reset_body)) },
            confirmButton = { TextButton(onClick = onResetConfirmed) { Text(stringResource(R.string.log_categories_reset)) } },
            dismissButton = { TextButton(onClick = onResetDismissed) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun GroupTitle(@StringRes text: Int) {
    Text(
        text = stringResource(text),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(top = 8.dp)
            .semantics { heading() },
    )
}

@Composable
private fun CategoryRow(category: LogCategory, @StringRes note: Int? = null, actions: @Composable () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label(category), style = MaterialTheme.typography.bodyLarge)
            if (note != null) {
                Text(
                    stringResource(note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        actions()
    }
}

@StringRes
private fun rowNote(category: LogCategory, hiddenByPrivacy: Set<LogCategory>, hasContraceptiveMethod: Boolean): Int? = when {
    category in hiddenByPrivacy -> R.string.log_categories_hidden_by_privacy
    category == LogCategory.Contraception && !hasContraceptiveMethod -> R.string.log_categories_needs_method
    else -> null
}

@Composable
private fun label(category: LogCategory): String = stringResource(category.titleRes())

/** The title of each card on the log screen. */
@StringRes
fun LogCategory.titleRes(): Int = when (this) {
    LogCategory.Levels -> R.string.daily_log_levels
    LogCategory.Flow -> R.string.daily_log_flow
    LogCategory.Mood -> R.string.daily_log_mood
    LogCategory.Symptoms -> R.string.daily_log_symptoms
    LogCategory.Discharge -> R.string.daily_log_discharge
    LogCategory.Digestion -> R.string.daily_log_digestion
    LogCategory.Sex -> R.string.daily_log_sex
    LogCategory.PregnancyTest -> R.string.daily_log_pregnancy_test
    LogCategory.OvulationTest -> R.string.daily_log_ovulation_test
    LogCategory.Water -> R.string.daily_log_water
    LogCategory.Weight -> R.string.daily_log_weight
    LogCategory.Temperature -> R.string.daily_log_temperature
    LogCategory.Note -> R.string.daily_log_note
    LogCategory.Contraception -> R.string.daily_log_contraception
}
