package com.fernandoyz.lottie.presentation.common

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.DailyLogEditing

/**
 * levels-scale: 5 dots growing from "Muy bajo" to "Muy alto"; only the chosen step is named, next to the title.
 * Tapping the chosen dot again clears it. Each dot is spoken as "Ánimo: Bueno".
 */
@Composable
fun LevelScale(@StringRes title: Int, labels: Array<String>, selected: Int?, onSelect: (Int) -> Unit) {
    val name = stringResource(title)
    val chosen = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.outline
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = name, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            selected?.let { Text(text = labels[it - 1], style = MaterialTheme.typography.labelLarge, color = chosen) }
        }
        Row(modifier = Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.SpaceBetween) {
            DailyLogEditing.LEVELS.forEach { level ->
                val isSelected = selected == level
                val spoken = stringResource(R.string.daily_log_level_step, name, labels[level - 1])
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(level) })
                        .semantics { contentDescription = spoken },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(LEVEL_DOT_BASE + LEVEL_DOT_STEP * level)
                            .then(
                                if (isSelected) Modifier.background(chosen, CircleShape) else Modifier.border(2.dp, outline, CircleShape),
                            ),
                    )
                }
            }
        }
    }
}

private val LEVEL_DOT_BASE = 14.dp
private val LEVEL_DOT_STEP = 4.dp
