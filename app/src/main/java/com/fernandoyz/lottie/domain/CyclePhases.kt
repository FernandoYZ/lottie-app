package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.MenstruationRecord
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

enum class CyclePhase { Menstrual, Follicular, Ovulation, Luteal }

/**
 * pregnancy-chance: how likely a pregnancy is on a day, in 3 levels on purpose (a percentage would look
 * more precise than an estimated ovulation allows). Based on the fertile window of about 6 days ending on
 * ovulation, with the peak on the 2 days before it (Wilcox et al., 1995). Low never means no risk, and this
 * is not a contraceptive method.
 */
enum class PregnancyChance { Low, Medium, High }

data class CycleDayInfo(
    /** 1 on the first day of the menstruation that starts the cycle. */
    val cycleDay: Int,
    /** Null outside menstruation when the phase cannot be calculated (see [CyclePhases]). */
    val phase: CyclePhase?,
    /** The next start comes from the estimate, not from a registered menstruation. */
    val basedOnEstimate: Boolean,
    /** Within the estimated fertile window: the 5 days before ovulation and the ovulation day. */
    val inFertileWindow: Boolean = false,
    /** Null when the ovulation cannot be estimated for this cycle. */
    val pregnancyChance: PregnancyChance? = null,
    /** contraception S4: the ovulation is not estimated because of a method that suppresses it. */
    val ovulationHidden: Boolean = false,
)

/**
 * Calendar-method approximation of the cycle phases (day-detail S2-S4, approved 2026-11-20).
 * Ovulation = next menstruation start - 14 days. Past cycles use the real next start; the current and
 * later cycles use the estimate, repeating its length. When the ovulation would fall inside the
 * menstruation the cycle is too short for this method and no other phase is given. Never a diagnosis.
 */
object CyclePhases {

    private const val DEFAULT_LUTEAL_DAYS = 14L

    /** Manual luteal phase if set (PREDICTIONS §6), for every cycle, past ones included. */
    private fun luteal(estimate: PeriodEstimate?): Long = estimate?.lutealDays?.toLong() ?: DEFAULT_LUTEAL_DAYS

    /** contraception S4: a method that suppresses ovulation makes it unknown in every cycle, past ones included. */
    private fun ovulates(estimate: PeriodEstimate?): Boolean = estimate?.ovulationEstimated != false
    private const val FERTILE_DAYS_BEFORE_OVULATION = 5L

    private data class Cycle(
        val start: LocalDate,
        val menstruationEnd: LocalDate,
        val nextStart: LocalDate?,
        val estimated: Boolean,
        val lutealDays: Long = DEFAULT_LUTEAL_DAYS,
        val ovulationEstimated: Boolean = true,
    ) {
        val ovulation: LocalDate? =
            nextStart?.minusDays(lutealDays)?.takeIf { ovulationEstimated && it.isAfter(menstruationEnd) }

        fun isFertile(date: LocalDate): Boolean =
            ovulation != null && !date.isAfter(ovulation) && !date.isBefore(ovulation.minusDays(FERTILE_DAYS_BEFORE_OVULATION))

        val fertileDays: List<LocalDate> =
            ovulation?.let { ov -> (FERTILE_DAYS_BEFORE_OVULATION downTo 0).map { ov.minusDays(it) } }.orEmpty()
    }

    fun dayInfo(
        date: LocalDate,
        records: List<MenstruationRecord>,
        estimate: PeriodEstimate?,
        today: LocalDate,
    ): CycleDayInfo? =
        dayInfoSorted(date, records.sortedBy { it.startDate }, estimate, today)

    /** Same as [dayInfo] with [sorted] already ordered by start, so a whole calendar sorts once (smooth-ui S2). */
    internal fun dayInfoSorted(date: LocalDate, sorted: List<MenstruationRecord>, estimate: PeriodEstimate?, today: LocalDate): CycleDayInfo? {
        val cycle = cycleAt(date, sorted, estimate, today) ?: return null
        val ovulation = cycle.ovulation
        val phase = when {
            !date.isAfter(cycle.menstruationEnd) -> CyclePhase.Menstrual
            ovulation == null -> null
            date.isBefore(ovulation) -> CyclePhase.Follicular
            date == ovulation -> CyclePhase.Ovulation
            else -> CyclePhase.Luteal
        }
        return CycleDayInfo(
            cycleDay = ChronoUnit.DAYS.between(cycle.start, date).toInt() + 1,
            phase = phase,
            basedOnEstimate = cycle.estimated,
            inFertileWindow = cycle.isFertile(date),
            pregnancyChance = ovulation?.let { pregnancyChance(ChronoUnit.DAYS.between(date, it)) },
            ovulationHidden = !cycle.ovulationEstimated,
        )
    }

    /**
     * [daysToOvulation] is positive before the ovulation. High: ovulation and the 2 days before. Medium: the
     * 3 days before those, and the day after the ovulation as a margin for the estimate. Low: the rest.
     */
    internal fun pregnancyChance(daysToOvulation: Long): PregnancyChance = when (daysToOvulation) {
        in 0L..HIGH_CHANCE_DAYS_BEFORE -> PregnancyChance.High
        in -1L..FERTILE_DAYS_BEFORE_OVULATION -> PregnancyChance.Medium
        else -> PregnancyChance.Low
    }

    private const val HIGH_CHANCE_DAYS_BEFORE = 2L

    /** home-day-focus: start, next start and ovulation of the cycle that contains [date]; null before the first record. */
    data class CycleSpan(val start: LocalDate, val nextStart: LocalDate?, val ovulation: LocalDate?)

    fun cycleSpan(date: LocalDate, records: List<MenstruationRecord>, estimate: PeriodEstimate?, today: LocalDate): CycleSpan? =
        cycleAt(date, records.sortedBy { it.startDate }, estimate, today)?.let { CycleSpan(it.start, it.nextStart, it.ovulation) }

    /** Phase of each day of [month] with cycle data, for the phase colours (PHASE_COLORS §1). */
    fun phasesFor(month: YearMonth, records: List<MenstruationRecord>, estimate: PeriodEstimate?, today: LocalDate): Map<LocalDate, CyclePhase> =
        (1..month.lengthOfMonth()).map(month::atDay)
            .mapNotNull { date -> dayInfo(date, records, estimate, today)?.phase?.let { date to it } }
            .toMap()

    /** Estimated ovulation days shown on the calendar: real cycles plus the estimated ones of the next 12 months. */
    fun ovulationDays(month: YearMonth, records: List<MenstruationRecord>, estimate: PeriodEstimate?, today: LocalDate): Set<LocalDate> =
        calendarCycles(records, estimate, today).mapNotNull { it.ovulation }.filter { YearMonth.from(it) == month }.toSet()

    /** Estimated fertile days shown on the calendar, for the same cycles as [ovulationDays]. */
    fun fertileDays(month: YearMonth, records: List<MenstruationRecord>, estimate: PeriodEstimate?, today: LocalDate): Set<LocalDate> =
        calendarCycles(records, estimate, today).flatMap { it.fertileDays }.filter { YearMonth.from(it) == month }.toSet()

    private fun calendarCycles(records: List<MenstruationRecord>, estimate: PeriodEstimate?, today: LocalDate): List<Cycle> =
        calendarCycles(records.sortedBy { it.startDate }, PeriodEstimation.upcoming(records, estimate, today), estimate, today)

    /** Ovulation and fertile days of every calendar cycle, for [CalendarMonthData]. */
    internal fun calendarOvulationAndFertileDays(
        sorted: List<MenstruationRecord>,
        upcoming: List<PeriodEstimate>,
        estimate: PeriodEstimate?,
        today: LocalDate,
    ): Pair<List<LocalDate>, List<LocalDate>> {
        val cycles = calendarCycles(sorted, upcoming, estimate, today)
        return cycles.mapNotNull { it.ovulation } to cycles.flatMap { it.fertileDays }
    }

    private fun calendarCycles(sorted: List<MenstruationRecord>, upcoming: List<PeriodEstimate>, estimate: PeriodEstimate?, today: LocalDate): List<Cycle> {
        val cycles = sorted.zipWithNext { current, next ->
            Cycle(current.startDate, current.shownEnd(today), next.startDate, estimated = false, lutealDays = luteal(estimate), ovulationEstimated = ovulates(estimate))
        } + listOfNotNull(
            sorted.lastOrNull()?.let { latest ->
                Cycle(latest.startDate, latest.shownEnd(today), estimate?.start, estimated = true, lutealDays = luteal(estimate), ovulationEstimated = ovulates(estimate))
            },
        )
        // Repeated estimated cycles (PREDICTIONS §2); each ends where the next estimated one starts.
        val repeated = (if (sorted.isEmpty()) emptyList() else upcoming).zipWithNext { current, next -> Cycle(current.start, current.end, next.start, estimated = true, lutealDays = luteal(estimate), ovulationEstimated = ovulates(estimate)) }
        return cycles + repeated
    }

    private fun cycleAt(
        date: LocalDate,
        sorted: List<MenstruationRecord>,
        estimate: PeriodEstimate?,
        today: LocalDate,
    ): Cycle? {
        val index = sorted.indexOfLast { !it.startDate.isAfter(date) }
        if (index < 0) return null
        val record = sorted[index]
        sorted.getOrNull(index + 1)?.let { next ->
            return Cycle(record.startDate, record.shownEnd(today), next.startDate, estimated = false, lutealDays = luteal(estimate), ovulationEstimated = ovulates(estimate))
        }

        // Latest record: the next start comes from the estimate.
        if (estimate == null || date.isBefore(estimate.start)) {
            return Cycle(record.startDate, record.shownEnd(today), estimate?.start, estimated = true, lutealDays = luteal(estimate), ovulationEstimated = ovulates(estimate))
        }
        // Beyond the estimated start: repeat the estimated cycle from it, with its usual length (PREDICTIONS §5).
        val length = estimate.cycleLengthDays?.toLong() ?: ChronoUnit.DAYS.between(record.startDate, estimate.start)
        if (length <= 0) return null
        val elapsedCycles = ChronoUnit.DAYS.between(estimate.start, date) / length
        val start = estimate.start.plusDays(elapsedCycles * length)
        val bleedingDays = ChronoUnit.DAYS.between(estimate.start, estimate.end)
        return Cycle(start, start.plusDays(bleedingDays), start.plusDays(length), estimated = true, lutealDays = luteal(estimate), ovulationEstimated = ovulates(estimate))
    }
}
