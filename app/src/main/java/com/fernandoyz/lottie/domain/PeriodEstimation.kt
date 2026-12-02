package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.MenstruationRecord
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Orientative estimate of the next menstruation. Never a certainty (PRODUCT §3, RNF-012). */
data class PeriodEstimate(
    val start: LocalDate,
    val end: LocalDate,
    /** Today is after the estimated start and no newer record exists. */
    val isPast: Boolean,
    /** The cycle length is the default because there are fewer than two registered starts. */
    val isApproximate: Boolean,
    /**
     * Length of the repeated estimated cycles. Differs from latest start to [start] after a delay
     * (PREDICTIONS §5); null falls back to that distance.
     */
    val cycleLengthDays: Int? = null,
    /** Days from ovulation to the next start (PREDICTIONS §6); null is the usual 14. */
    val lutealDays: Int? = null,
    /**
     * contraception S4: false with a method that suppresses ovulation; then no ovulation, fertile window,
     * pregnancy chance or ovulation-based phase is estimated, while the menstruation estimates stay.
     */
    val ovulationEstimated: Boolean = true,
)

/** The user moved a late estimate to [start]; only applies while [latestStart] is still the latest registered start. */
data class PredictionDelay(val latestStart: LocalDate, val start: LocalDate)

/** "¿Retraso?" and the cycles left out of the means (PREDICTIONS §5). */
data class PredictionAdjustments(
    val excludedRecordIds: Set<Long> = emptySet(),
    val delay: PredictionDelay? = null,
    /** Manual menstruation length, 1-12 days (PREDICTIONS §6); null learns it from the history. */
    val periodDays: Int? = null,
    /** Manual luteal phase, 8-17 days (PREDICTIONS §6); null uses 14. */
    val lutealDays: Int? = null,
)

/**
 * Estimation rules (STAGE_4 §3, approved 2026-11-20).
 * Start = latest start + cycle length (manual value, else history mean, else 28).
 * End = start + period length (history mean, else 6) - 1.
 */
object PeriodEstimation {

    fun estimate(
        records: List<MenstruationRecord>,
        manualCycleLengthDays: Int?,
        today: LocalDate,
        adjustments: PredictionAdjustments = PredictionAdjustments(),
    ): PeriodEstimate? {
        val latest = records.maxByOrNull { it.startDate } ?: return null
        val excluded = adjustments.excludedRecordIds
        val learnedCycle = CycleStatistics.averageCycleLengthDays(records, excluded)
        val cycle = manualCycleLengthDays ?: learnedCycle ?: CycleStatistics.DEFAULT_CYCLE_LENGTH_DAYS
        val usualStart = latest.startDate.plusDays(cycle.toLong())
        // A delay only moves the estimate later, and a newer registered start ends it.
        val delayed = adjustments.delay
            ?.takeIf { it.latestStart == latest.startDate && it.start.isAfter(usualStart) }
            ?.start
        val start = delayed ?: usualStart
        val end = start.plusDays(CycleStatistics.periodLengthDays(records, today, excluded, adjustments.periodDays) - 1L)

        return PeriodEstimate(
            start = start,
            end = end,
            isPast = today.isAfter(start),
            isApproximate = manualCycleLengthDays == null && learnedCycle == null,
            cycleLengthDays = cycle,
            lutealDays = adjustments.lutealDays,
        )
    }

    /** Predictions are shown for cycles starting within this many months after today (PREDICTIONS §1). */
    private const val UPCOMING_MONTHS = 12L

    /**
     * The next [estimate] followed by its repetitions (PREDICTIONS §1, approved 2026-11-21): each start is the
     * previous one plus the estimated cycle length, each lasts like [estimate]; starts up to 12 months after today.
     */
    fun upcoming(records: List<MenstruationRecord>, estimate: PeriodEstimate?, today: LocalDate): List<PeriodEstimate> {
        if (estimate == null) return emptyList()
        val latest = records.maxByOrNull { it.startDate } ?: return listOf(estimate)
        val cycleDays = estimate.cycleLengthDays?.toLong() ?: ChronoUnit.DAYS.between(latest.startDate, estimate.start)
        if (cycleDays <= 0) return listOf(estimate)
        val periodDays = ChronoUnit.DAYS.between(estimate.start, estimate.end)
        val limit = today.plusMonths(UPCOMING_MONTHS)
        return generateSequence(estimate.start) { it.plusDays(cycleDays) }
            .takeWhile { it == estimate.start || !it.isAfter(limit) }
            .map { start -> estimate.copy(start = start, end = start.plusDays(periodDays), isPast = today.isAfter(start)) }
            .toList()
    }
}
