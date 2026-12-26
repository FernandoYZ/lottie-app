package com.fernandoyz.lottie.presentation.calendar

import com.fernandoyz.lottie.presentation.common.LottiePrimaryButton
import com.fernandoyz.lottie.presentation.common.LottieSecondaryButton
import com.fernandoyz.lottie.presentation.common.SheetShape
import com.fernandoyz.lottie.presentation.common.LottieAlertDialog
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.ContraceptionMark
import com.fernandoyz.lottie.domain.CycleDayInfo
import com.fernandoyz.lottie.domain.CyclePhase
import com.fernandoyz.lottie.domain.PregnancyChance
import com.fernandoyz.lottie.domain.DayAction
import com.fernandoyz.lottie.domain.DayMark
import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.withoutSexualContent
import com.fernandoyz.lottie.presentation.common.LocalHideSexualContent
import com.fernandoyz.lottie.presentation.common.Tag
import com.fernandoyz.lottie.presentation.common.formatLongDate
import com.fernandoyz.lottie.presentation.common.iconRes
import com.fernandoyz.lottie.presentation.common.textRes
import com.fernandoyz.lottie.presentation.common.tint
import com.fernandoyz.lottie.presentation.dailylog.DailyLogSummary
import java.time.LocalDate

/**
 * Detail of a calendar day, opened with a tap (day-detail S1-S4), with its daily log and
 * "Registrar este día" (DAILY_LOG §2, §5). [onOpenDailyLog] is null for future days.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayDetailSheet(
    date: LocalDate,
    mark: DayMark?,
    info: CycleDayInfo?,
    log: DailyLog?,
    onOpenDailyLog: (() -> Unit)?,
    onDismiss: () -> Unit,
    actions: List<DayAction> = emptyList(),
    onAction: (DayAction) -> Unit = {},
    contraception: ContraceptionMark? = null,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = SheetShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        // e2e: the sheet is its own window, so it repeats the root's testTagsAsResourceId.
        @OptIn(ExperimentalComposeUiApi::class)
        DayDetailContent(
            date = date,
            mark = mark,
            info = info,
            log = log,
            onOpenDailyLog = onOpenDailyLog,
            actions = actions,
            onAction = onAction,
            contraception = contraception,
            modifier = Modifier.semantics { testTagsAsResourceId = true },
        )
    }
}

/**
 * settings-day-detail S2: the date, one row of short tags ("Día 12 · Folicular · Fértil"), the log as tags
 * and "Registrar este día". The explanations and the disclaimer open from ⓘ ("Cómo se calcula").
 */
@Composable
fun DayDetailContent(
    date: LocalDate,
    mark: DayMark?,
    info: CycleDayInfo?,
    modifier: Modifier = Modifier,
    log: DailyLog? = null,
    onOpenDailyLog: (() -> Unit)? = null,
    actions: List<DayAction> = emptyList(),
    onAction: (DayAction) -> Unit = {},
    contraception: ContraceptionMark? = null,
) {
    var showInfo by rememberSaveable { mutableStateOf(false) }
    val estimated = info != null && info.basedOnEstimate && info.phase != null && info.phase != CyclePhase.Menstrual

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = formatLongDate(date).replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            if (info != null) {
                IconButton(onClick = { showInfo = true }) {
                    Icon(painterResource(R.drawable.ic_solar_info_circle_linear), contentDescription = stringResource(R.string.day_detail_info_action))
                }
            }
        }

        val tags = buildList {
            mark?.let { add(stringResource(it.tagRes())) }
            if (info != null) {
                add(stringResource(R.string.day_detail_cycle_day_short, info.cycleDay))
                // A marked menstruation day already says it: "Menstrual" would repeat it.
                when {
                    info.phase == null -> add(stringResource(R.string.day_detail_phase_unavailable_short))
                    info.phase != CyclePhase.Menstrual || mark == null -> add(stringResource(info.phase.nameRes()))
                }
                // pregnancy-chance: replaces "Fértil" with what it means; the explanation is behind ⓘ.
                info.pregnancyChance?.let { add(stringResource(it.labelRes())) }
                if (estimated) add(stringResource(R.string.day_detail_estimated_short))
            }
        }
        if (tags.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tags.forEach { Tag(it) }
            }
        }
        if (info == null) {
            Text(text = stringResource(R.string.day_detail_no_cycle), style = MaterialTheme.typography.bodyMedium)
        }

        contraception?.let { mark ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(painterResource(mark.iconRes()), contentDescription = null, tint = mark.tint(), modifier = Modifier.size(20.dp))
                Text(text = stringResource(mark.textRes()), style = MaterialTheme.typography.bodyLarge)
            }
        }

        val hideSexualContent = LocalHideSexualContent.current
        log?.let { DailyLogSummary(if (hideSexualContent) it.withoutSexualContent() else it) }
        // day-detail-actions: mark the menstruation from here, without edit mode.
        if (actions.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                actions.forEach { action ->
                    LottieSecondaryButton(onClick = { onAction(action) }, modifier = Modifier.weight(1f).testTag(action.testTag())) {
                        Text(stringResource(action.labelRes()))
                    }
                }
            }
        }
        onOpenDailyLog?.let { open ->
            LottiePrimaryButton(onClick = open, modifier = Modifier.testTag(DAY_DETAIL_LOG_TAG)) {
                Text(stringResource(R.string.day_detail_log_action))
            }
        }
    }

    if (showInfo && info != null) {
        LottieAlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text(stringResource(R.string.day_detail_info_action)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // contraception S4: without an estimated ovulation the phase is missing for that reason.
                    if (info.ovulationHidden) {
                        Text(stringResource(R.string.contraception_ovulation_hidden))
                    } else if (info.phase == null) {
                        Text(stringResource(R.string.day_detail_phase_unavailable))
                    }
                    if (estimated) Text(stringResource(R.string.day_detail_based_on_estimate))
                    if (info.pregnancyChance != null) Text(stringResource(R.string.pregnancy_chance_info))
                    Text(stringResource(R.string.day_detail_disclaimer))
                }
            },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text(stringResource(R.string.action_close)) } },
        )
    }
}

@StringRes
fun CyclePhase.nameRes(): Int = when (this) {
    CyclePhase.Menstrual -> R.string.phase_menstrual
    CyclePhase.Follicular -> R.string.phase_follicular
    CyclePhase.Ovulation -> R.string.phase_ovulation
    CyclePhase.Luteal -> R.string.phase_luteal
}

@StringRes
fun PregnancyChance.labelRes(): Int = when (this) {
    PregnancyChance.Low -> R.string.pregnancy_chance_low
    PregnancyChance.Medium -> R.string.pregnancy_chance_medium
    PregnancyChance.High -> R.string.pregnancy_chance_high
}

@StringRes
private fun DayMark.tagRes(): Int = when (this) {
    DayMark.Registered -> R.string.day_detail_mark_registered
    DayMark.Upcoming -> R.string.day_detail_mark_upcoming
    DayMark.Estimated -> R.string.day_detail_mark_estimated
}

const val DAY_DETAIL_LOG_TAG = "day_detail_log"

/** e2e: "day_detail_add", "day_detail_change_end", "day_detail_delete" or "day_detail_start_in_future". */
private fun DayAction.testTag(): String = when (this) {
    is DayAction.Add -> "day_detail_add"
    is DayAction.ChangeEnd -> "day_detail_change_end"
    is DayAction.Delete -> "day_detail_delete"
    DayAction.StartInFuture -> "day_detail_start_in_future"
}

@StringRes
private fun DayAction.labelRes(): Int = when (this) {
    is DayAction.Add -> R.string.day_detail_started_here
    is DayAction.ChangeEnd -> R.string.day_detail_ended_here
    is DayAction.Delete -> R.string.day_detail_delete
    DayAction.StartInFuture -> R.string.day_detail_started_here
}

/** home-ux: the short form for Home's one-line summary ("Embarazo: alta"). */
@StringRes
fun PregnancyChance.shortLabelRes(): Int = when (this) {
    PregnancyChance.Low -> R.string.pregnancy_chance_short_low
    PregnancyChance.Medium -> R.string.pregnancy_chance_short_medium
    PregnancyChance.High -> R.string.pregnancy_chance_short_high
}
