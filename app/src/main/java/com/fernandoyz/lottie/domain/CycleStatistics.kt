package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.MenstruationRecord
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/**
 * Values learned from the user's own history (STAGE_4 §3, approved 2026-11-20).
 * Means are rounded half up; defaults apply while there is not enough data.
 * [excluded] holds the ids of the records that start a cycle left out of the means (PREDICTIONS §5).
 */
object CycleStatistics {

    const val DEFAULT_CYCLE_LENGTH_DAYS = 28
    const val DEFAULT_PERIOD_LENGTH_DAYS = 6

    /** Longer gaps are a missing record, not a cycle: left out of the mean so an old record does not skew predictions (past-periods S2). */
    const val MAX_CYCLE_LENGTH_DAYS = 90L

    /** Mean days between consecutive starts, without the excluded cycles and those over [MAX_CYCLE_LENGTH_DAYS]; null when no cycle is left. */
    fun averageCycleLengthDays(records: List<MenstruationRecord>, excluded: Set<Long> = emptySet()): Int? {
        val lengths = records.sortedBy { it.startDate }
            .zipWithNext()
            .filter { (start, _) -> start.id !in excluded }
            .map { (start, next) -> ChronoUnit.DAYS.between(start.startDate, next.startDate) }
            .filter { it <= MAX_CYCLE_LENGTH_DAYS }
        return if (lengths.isEmpty()) null else lengths.average().roundToInt()
    }

    /**
     * Mean duration of finished records, without the excluded cycles. A record whose end is after [today]
     * still holds auto-filled days that may be unmarked, so it is not counted yet.
     */
    fun averagePeriodLengthDays(records: List<MenstruationRecord>, today: LocalDate, excluded: Set<Long> = emptySet()): Int? {
        val leftOut = effectiveExclusions(records, excluded)
        val durations = records
            .filter { it.id !in leftOut && it.endDate != null && !it.endDate.isAfter(today) }
            .mapNotNull { it.durationDays }
        return if (durations.isEmpty()) null else durations.average().roundToInt()
    }

    /** Days filled when a start is tapped, and the estimated duration: the manual value first (PREDICTIONS §6). */
    fun periodLengthDays(records: List<MenstruationRecord>, today: LocalDate, excluded: Set<Long> = emptySet(), manual: Int? = null): Int =
        manual ?: averagePeriodLengthDays(records, today, excluded) ?: DEFAULT_PERIOD_LENGTH_DAYS

    /** The current cycle has no length yet, so it is never excluded, even if it was before a later record was deleted. */
    fun effectiveExclusions(records: List<MenstruationRecord>, excluded: Set<Long>): Set<Long> {
        if (excluded.isEmpty()) return excluded
        val latest = records.maxByOrNull { it.startDate }?.id
        return excluded - setOfNotNull(latest)
    }
}
