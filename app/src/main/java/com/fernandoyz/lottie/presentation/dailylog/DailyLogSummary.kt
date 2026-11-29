package com.fernandoyz.lottie.presentation.dailylog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.presentation.common.Tag

/**
 * The day's log as short tags, for the day detail (DAILY_LOG §5, settings-day-detail S2). A value that
 * says what it is stands alone ("Calma", "36.50 °C"); levels, flow, tests and water keep their category.
 */
@Composable
fun DailyLogSummary(log: DailyLog, modifier: Modifier = Modifier) {
    val moodLabels = stringArrayResource(R.array.mood_levels)
    val energyLabels = stringArrayResource(R.array.energy_levels)

    @Composable
    fun labelled(category: Int, value: String) = stringResource(R.string.day_detail_log_item, stringResource(category), value)

    val tags = buildList {
        log.moodLevel?.let { add(labelled(R.string.daily_log_mood_level, moodLabels[it - 1])) }
        log.energyLevel?.let { add(labelled(R.string.daily_log_energy_level, energyLabels[it - 1])) }
        log.flow?.let { add(labelled(R.string.daily_log_flow, stringResource(it.labelRes()))) }
        if (log.clots) add(stringResource(R.string.flow_clots))
        log.moods.forEach { add(stringResource(it.labelRes())) }
        log.symptoms.forEach { add(stringResource(it.labelRes())) }
        log.discharge.forEach { add(stringResource(it.labelRes())) }
        log.digestion.forEach { add(stringResource(it.labelRes())) }
        log.sex.forEach { add(stringResource(it.labelRes())) }
        log.sexDrive?.let { add(stringResource(it.labelRes())) }
        log.pregnancyTest?.let { add(labelled(R.string.daily_log_pregnancy_test, stringResource(it.labelRes()))) }
        log.ovulationTest?.let { add(labelled(R.string.daily_log_ovulation_test, stringResource(it.labelRes()))) }
        if (log.waterMl > 0) {
            add(labelled(R.string.daily_log_water, stringResource(R.string.daily_log_water_amount, formatDecimal(log.waterMl, 3))))
        }
        log.weightTenthsKg?.let { add(stringResource(R.string.daily_log_weight_value, formatDecimal(it, 1))) }
        log.temperatureHundredthsC?.let { add(stringResource(R.string.daily_log_temperature_value, formatDecimal(it, 2))) }
    }
    val title = log.noteTitle.trim()
    val note = log.note.trim()

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (tags.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tags.forEach { Tag(it) }
            }
        }
        // "Diario" (DAILY_LOG §11): the title above the text.
        if (title.isNotEmpty()) Text(title, style = MaterialTheme.typography.titleSmall)
        if (note.isNotEmpty()) Text(note, style = MaterialTheme.typography.bodyMedium)
    }
}
