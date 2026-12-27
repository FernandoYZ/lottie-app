package com.fernandoyz.lottie.presentation.home

import com.fernandoyz.lottie.presentation.common.LottiePrimaryButton
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.fernandoyz.lottie.presentation.common.SheetShape
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import com.fernandoyz.lottie.presentation.common.LottieChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.DayAction
import com.fernandoyz.lottie.domain.MenstruationButton
import com.fernandoyz.lottie.domain.model.SexActivity
import com.fernandoyz.lottie.domain.model.Symptom
import com.fernandoyz.lottie.presentation.common.LevelScale
import com.fernandoyz.lottie.presentation.common.MoodFaces
import com.fernandoyz.lottie.presentation.dailylog.labelRes
import com.fernandoyz.lottie.presentation.history.HistoryUiState
import com.fernandoyz.lottie.presentation.history.QuickLog
import com.fernandoyz.lottie.presentation.history.messageRes

/** home-actions S1: what the third button and its sheet write on the action day. */
data class HomeQuickActions(
    val onSexToggled: (SexActivity) -> Unit = {},
    val onSymptomToggled: (Symptom) -> Unit = {},
    val onContraceptionToggled: () -> Unit = {},
)

const val HOME_MENSTRUATION_BUTTON_TAG = "home_menstruation_button"
const val HOME_LOG_DAY_BUTTON_TAG = "home_log_day_button"
const val HOME_QUICK_BUTTON_TAG = "home_quick_button"

/** Small enough for "Anticonceptivo" in one of the three columns at the largest system font. */
private val ACTION_MIN_FONT = 6.sp

/**
 * home-actions S1, S2: three buttons in three columns ("Menstruación", "¿Cómo me siento?" and "Sexo", or
 * "Anticonceptivo"/"Síntomas" with sexual content hidden), the mood scale and "¿Retraso?". They act on
 * today or on the focused past day.
 */
@Composable
internal fun DayActions(
    uiState: HistoryUiState,
    onMainAction: () -> Unit,
    onOpenDailyLog: () -> Unit,
    onEditMenstruations: () -> Unit,
    onDelayToTomorrow: () -> Unit,
    onMood: (Int) -> Unit,
    quickActions: HomeQuickActions,
) {
    var sheet by rememberSaveable { mutableStateOf<QuickLog?>(null) }
    val isToday = uiState.actionDay == uiState.today
    val log = uiState.actionDayLog
    val haptics = LocalHapticFeedback.current
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        // The three are as tall as the tallest one, also when a large font wraps only some of them.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            val button = uiState.menstruationButton
            ActionButton(
                icon = R.drawable.ic_solar_waterdrop_linear,
                title = R.string.home_button_menstruation,
                detail = button?.labelRes(isToday),
                enabled = button != null && !uiState.isWriting,
                // "Editar" opens the calendar in edit mode (HOME §7.1).
                // A soft confirm tick when the period is logged, so the write is felt as well as seen.
                onClick = if (button == MenstruationButton.Edit) {
                    onEditMenstruations
                } else {
                    { haptics.performHapticFeedback(HapticFeedbackType.Confirm); onMainAction() }
                },
                tag = HOME_MENSTRUATION_BUTTON_TAG,
                modifier = Modifier.weight(1f),
                primary = true,
            )
            // The full log of the day; the mood scale below already answers how the day feels.
            ActionButton(
                icon = R.drawable.ic_solar_pen_linear,
                title = R.string.home_button_log_day,
                detail = null,
                onClick = onOpenDailyLog,
                tag = HOME_LOG_DAY_BUTTON_TAG,
                modifier = Modifier.weight(1f),
            )
            when (uiState.quickLog) {
                QuickLog.Sex -> ActionButton(
                    icon = R.drawable.ic_solar_heart_linear,
                    title = R.string.home_button_sex,
                    detail = null,
                    onClick = { sheet = QuickLog.Sex },
                    tag = HOME_QUICK_BUTTON_TAG,
                    modifier = Modifier.weight(1f),
                )

                QuickLog.Contraception -> {
                    val done = log?.contraception == true
                    ActionButton(
                        icon = if (done) R.drawable.ic_solar_check_circle_bold else R.drawable.ic_solar_check_circle_linear,
                        title = R.string.home_button_contraception,
                        detail = if (done) R.string.home_button_contraception_done else R.string.home_button_contraception_pending,
                        onClick = quickActions.onContraceptionToggled,
                        tag = HOME_QUICK_BUTTON_TAG,
                        modifier = Modifier.weight(1f),
                    )
                }

                QuickLog.Symptoms -> ActionButton(
                    icon = R.drawable.ic_solar_clipboard_list_linear,
                    title = R.string.home_button_symptoms,
                    detail = null,
                    onClick = { sheet = QuickLog.Symptoms },
                    tag = HOME_QUICK_BUTTON_TAG,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        // home-ux: the most logged item, in one tap without leaving Home; the same scale as the daily log.
        LevelScale(
            title = R.string.daily_log_mood_level,
            labels = stringArrayResource(R.array.mood_levels),
            selected = log?.moodLevel,
            onSelect = onMood,
            icons = MoodFaces,
        )
        if (isToday && uiState.canDelay) DelayButton(enabled = !uiState.isWriting, onDelayToTomorrow, onEditMenstruations)
        uiState.rejection?.let { Text(stringResource(it.messageRes()), color = MaterialTheme.colorScheme.error) }
        if (uiState.writeFailed) {
            Text(stringResource(R.string.home_write_error), color = MaterialTheme.colorScheme.error)
        }
    }

    when (sheet) {
        QuickLog.Sex -> QuickSheet(
            title = R.string.home_button_sex,
            options = SexActivity.entries.map { it.labelRes() to (it in log?.sex.orEmpty()) },
            onToggle = { quickActions.onSexToggled(SexActivity.entries[it]) },
            onDismiss = { sheet = null },
        )

        QuickLog.Symptoms -> QuickSheet(
            title = R.string.home_button_symptoms,
            options = Symptom.entries.map { it.labelRes() to (it in log?.symptoms.orEmpty()) },
            onToggle = { quickActions.onSymptomToggled(Symptom.entries[it]) },
            onDismiss = { sheet = null },
        )

        QuickLog.Contraception, null -> Unit
    }
}

@StringRes
private fun MenstruationButton.labelRes(isToday: Boolean): Int = when (this) {
    is MenstruationButton.Finish -> if (isToday) R.string.home_button_finished_today else R.string.home_button_finished_this_day
    // Extending a menstruation that ended the day before moves its end, so it reads as "Terminó".
    is MenstruationButton.Start -> when (action) {
        is DayAction.ChangeEnd -> if (isToday) R.string.home_button_finished_today else R.string.home_button_finished_this_day
        else -> if (isToday) R.string.home_button_started_today else R.string.home_button_started_this_day
    }
    MenstruationButton.Edit -> R.string.home_button_edit
}

/** One column: icon, word and, when there is one, what the tap does. Two lines at most so large fonts fit. */
@Composable
private fun ActionButton(
    @DrawableRes icon: Int,
    @StringRes title: Int,
    @StringRes detail: Int?,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    /** The main action of Home (HOME §5): filled, so it stands out from the other two. */
    primary: Boolean = false,
) {
    val content: @Composable RowScope.() -> Unit = {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(22.dp))
            val word = stringResource(title)
            val style = MaterialTheme.typography.labelLarge
            if (' ' in word) {
                Text(word, style = style, textAlign = TextAlign.Center)
            } else {
                // A single word has nowhere to wrap: with a large font it shrinks to fit instead of breaking.
                Text(
                    word,
                    style = style,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = ACTION_MIN_FONT, maxFontSize = style.fontSize),
                )
            }
            detail?.let {
                Text(
                    stringResource(it),
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    color = LocalContentColor.current.copy(alpha = 0.8f),
                )
            }
        }
    }
    val padding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
    val buttonModifier = modifier.fillMaxHeight().heightIn(min = 72.dp).testTag(tag)
    if (primary) {
        Button(onClick, buttonModifier, enabled, shape = MaterialTheme.shapes.large, contentPadding = padding, content = content)
    } else {
        Button(
            onClick, buttonModifier, enabled,
            shape = MaterialTheme.shapes.large,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest, contentColor = MaterialTheme.colorScheme.onSurface),
            contentPadding = padding,
            content = content,
        )
    }
}

/** home-actions S1: the options of "Sexo" or "Síntomas"; each tap is saved at once on the action day. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickSheet(
    @StringRes title: Int,
    options: List<Pair<Int, Boolean>>,
    onToggle: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = SheetShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEachIndexed { index, (label, selected) ->
                    LottieChip(stringResource(label), selected, onClick = { onToggle(index) })
                }
            }
            LottiePrimaryButton(onClick = onDismiss, modifier = Modifier.padding(top = 8.dp)) { Text(stringResource(R.string.home_quick_close)) }
        }
    }
}

