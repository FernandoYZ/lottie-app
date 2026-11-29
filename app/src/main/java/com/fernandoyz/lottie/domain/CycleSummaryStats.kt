package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import java.time.LocalDate
import kotlin.math.roundToInt

/** Tabs of the cycle summary (CYCLE_SUMMARY §2). */
enum class SummaryRange { WholeCycle, Menstrual, Follicular, Ovulation, Luteal }

/** "Coágulos de sangre" is a checkbox, not an enum value, so it gets its own key in the ranking. */
enum class ExtraOption { Clots }

data class DayLevels(val date: LocalDate, val mood: Int?, val energy: Int?)

data class RangeSummary(
    /** Days of the range up to today, in order. */
    val days: List<LocalDate>,
    val loggedDays: Int,
    /** One entry per day of [days]; null levels where nothing was logged. */
    val levels: List<DayLevels>,
    /** Up to [CycleSummaryStats.TOP_OPTIONS] options with how many days they were marked, highest first. */
    val topOptions: List<Pair<Any, Int>>,
    /** Weight, temperature and water per day of [days] (CYCLE_SUMMARY §4). */
    val body: BodySummary = BodySummary(),
    /** "Diario" entries of [days], newest first (DAILY_LOG §11). */
    val journal: List<JournalEntry> = emptyList(),
)

/** One day of "Diario": the title is empty when there is none. */
data class JournalEntry(val date: LocalDate, val title: String, val text: String)

/** Values per day, null where nothing was logged. Counts only, no interpretation (CYCLE_SUMMARY §4.5). */
data class BodySummary(
    /** Hundredths of °C. */
    val temperatures: List<Int?> = emptyList(),
    /** Tenths of kg. */
    val weights: List<Int?> = emptyList(),
    /** Millilitres; a day with 0 ml counts as not logged. */
    val water: List<Int?> = emptyList(),
) {
    val temperatureRange: IntRange? = temperatures.filterNotNull().takeIf { it.isNotEmpty() }?.let { it.min()..it.max() }

    val firstWeight: Int? = weights.firstOrNull { it != null }

    val lastWeight: Int? = weights.lastOrNull { it != null }

    val waterDays: Int = water.count { it != null }

    /** Rounded to a tenth of a litre, as it is shown. */
    val waterAverageMl: Int? = water.filterNotNull().takeIf { it.isNotEmpty() }?.let { (it.average() / 100).roundToInt() * 100 }
}

/**
 * The user's own logs of one cycle, whole or by phase (CYCLE_SUMMARY §2). Counts only: no comparisons,
 * no interpretations. Phases come from [CyclePhases.dayInfo], as in the day detail.
 */
object CycleSummaryStats {

    const val TOP_OPTIONS = 5

    fun summarize(
        cycle: CycleSummary,
        range: SummaryRange,
        records: List<MenstruationRecord>,
        estimate: PeriodEstimate?,
        logs: Map<LocalDate, DailyLog>,
        today: LocalDate,
        /** Categories left out of "Lo más registrado", e.g. sexual content when hidden (SECURITY §5). */
        hidden: Set<LogCategory> = emptySet(),
    ): RangeSummary {
        val last = minOf(cycle.end ?: today, today)
        val cycleDays = generateSequence(cycle.start) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }.toList()
        val days = if (range == SummaryRange.WholeCycle) {
            cycleDays
        } else {
            val sorted = records.sortedBy { it.startDate }
            cycleDays.filter { CyclePhases.dayInfoSorted(it, sorted, estimate, today)?.phase == range.phase() }
        }
        val dayLogs = days.mapNotNull { logs[it] }

        // Stable sort: ties keep the log screen order built by LogOptions.marked().
        val counts = linkedMapOf<Any, Int>()
        dayLogs.forEach { log -> LogOptions.marked(log).filter { LogOptions.categoryOf(it) !in hidden }.forEach { counts[it] = (counts[it] ?: 0) + 1 } }
        val ranked = counts.entries.sortedWith(compareByDescending<Map.Entry<Any, Int>> { it.value }.thenBy { LogOptions.order(it.key) })

        return RangeSummary(
            days = days,
            loggedDays = dayLogs.size,
            levels = days.map { DayLevels(it, logs[it]?.moodLevel, logs[it]?.energyLevel) },
            topOptions = ranked.take(TOP_OPTIONS).map { it.key to it.value },
            body = BodySummary(
                temperatures = days.map { logs[it]?.temperatureHundredthsC },
                weights = days.map { logs[it]?.weightTenthsKg },
                water = days.map { day -> logs[day]?.waterMl?.takeIf { it > 0 } },
            ),
            journal = dayLogs
                .filter { it.noteTitle.isNotBlank() || it.note.isNotBlank() }
                .sortedByDescending { it.date }
                .map { JournalEntry(it.date, it.noteTitle.trim(), it.note.trim()) },
        )
    }

    private fun SummaryRange.phase(): CyclePhase? = when (this) {
        SummaryRange.WholeCycle -> null
        SummaryRange.Menstrual -> CyclePhase.Menstrual
        SummaryRange.Follicular -> CyclePhase.Follicular
        SummaryRange.Ovulation -> CyclePhase.Ovulation
        SummaryRange.Luteal -> CyclePhase.Luteal
    }
}
