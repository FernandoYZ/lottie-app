package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import java.time.LocalDate

/** [byPhase]: the options come from the same phase of earlier cycles, not from the last 90 days. */
data class QuickLogSuggestions(val options: List<Any> = emptyList(), val byPhase: Boolean = false)

/**
 * "Lo que más registras en esta fase" (DAILY_LOG §10.2): the options the user marked most, from their
 * own logs only. No table of "common symptoms": Lottie cannot back health claims. The day being
 * logged is never counted, so the row stays still while tapping.
 */
object QuickLog {

    const val MAX_OPTIONS = 4
    const val FALLBACK_DAYS = 90L

    fun suggest(
        date: LocalDate,
        logs: Map<LocalDate, DailyLog>,
        records: List<MenstruationRecord>,
        estimate: PeriodEstimate?,
        visible: List<LogCategory>,
        today: LocalDate,
    ): QuickLogSuggestions {
        val shown = visible.toSet()
        // Sorted once: dayInfo runs for every stored log below (smooth-ui S4).
        val sorted = records.sortedBy { it.startDate }
        val info = CyclePhases.dayInfoSorted(date, sorted, estimate, today)
        val phase = info?.phase
        if (phase != null) {
            val cycleStart = date.minusDays(info.cycleDay - 1L)
            val sameDays = logs.values.filter {
                it.date.isBefore(cycleStart) && CyclePhases.dayInfoSorted(it.date, sorted, estimate, today)?.phase == phase
            }
            val ranked = rank(sameDays, shown)
            if (ranked.isNotEmpty()) return QuickLogSuggestions(ranked, byPhase = true)
        }
        val from = date.minusDays(FALLBACK_DAYS)
        val recent = logs.values.filter { !it.date.isBefore(from) && it.date.isBefore(date) }
        return QuickLogSuggestions(rank(recent, shown), byPhase = false)
    }

    /** Most marked first; ties go to the most recently marked, then to the log screen order. */
    private fun rank(days: List<DailyLog>, shown: Set<LogCategory>): List<Any> {
        val counts = mutableMapOf<Any, Int>()
        val lastSeen = mutableMapOf<Any, LocalDate>()
        days.forEach { log ->
            LogOptions.marked(log).filter { LogOptions.categoryOf(it) in shown }.forEach { option ->
                counts[option] = (counts[option] ?: 0) + 1
                lastSeen[option] = maxOf(lastSeen[option] ?: log.date, log.date)
            }
        }
        return counts.keys
            .sortedWith(
                compareByDescending<Any> { counts.getValue(it) }
                    .thenByDescending { lastSeen.getValue(it) }
                    .thenBy { LogOptions.order(it) },
            )
            .take(MAX_OPTIONS)
    }
}
