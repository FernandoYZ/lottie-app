package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.MenstruationRecord
import java.time.LocalDate
import java.time.YearMonth

/** Where the "Hoy" button points (CALENDAR_VIEW §6.3); null while the current month is visible. */
enum class TodayDirection { Up, Down }

/** Day-of-month ranges of a month's menstruations, for the year view's spoken description (CALENDAR_VIEW §6.4). */
data class MonthMarksSummary(val registered: List<IntRange>, val estimated: List<IntRange>)

/** The vertical month list and the year view (CALENDAR_VIEW §6). */
object CalendarNavigation {

    /** Predictions reach 12 months after today (PREDICTIONS §1), so the list ends there. */
    private const val MONTHS_AHEAD = 12L

    /**
     * From the first registered menstruation, or a year back without records, to 12 months after today.
     * There is no lower bound (past-periods S1): [loadedFrom] is the earliest month loaded while scrolling up.
     */
    fun months(records: List<MenstruationRecord>, today: LocalDate, loadedFrom: YearMonth? = null): List<YearMonth> {
        val first = start(records, today, loadedFrom)
        val last = YearMonth.from(today).plusMonths(MONTHS_AHEAD)
        return generateSequence(first) { it.plusMonths(1) }.takeWhile { !it.isAfter(last) }.toList()
    }

    /** The start after loading one more year above the list. */
    fun earlierStart(records: List<MenstruationRecord>, today: LocalDate, loadedFrom: YearMonth?): YearMonth =
        start(records, today, loadedFrom).minusYears(1)

    private fun start(records: List<MenstruationRecord>, today: LocalDate, loadedFrom: YearMonth?): YearMonth {
        val current = YearMonth.from(today)
        val first = records.minOfOrNull { YearMonth.from(it.startDate) }?.let { minOf(it, current) } ?: current.minusYears(1)
        return if (loadedFrom == null) first else minOf(first, loadedFrom)
    }

    fun todayDirection(firstVisible: Int, lastVisible: Int, todayIndex: Int): TodayDirection? = when {
        todayIndex < firstVisible -> TodayDirection.Up
        todayIndex > lastVisible -> TodayDirection.Down
        else -> null
    }

    /** Registered and still-expected registered days count as menstruation; estimated days apart. */
    fun describe(marks: Map<LocalDate, DayMark>): MonthMarksSummary = MonthMarksSummary(
        registered = ranges(marks.filterValues { it != DayMark.Estimated }.keys),
        estimated = ranges(marks.filterValues { it == DayMark.Estimated }.keys),
    )

    private fun ranges(days: Set<LocalDate>): List<IntRange> {
        val sorted = days.map { it.dayOfMonth }.sorted()
        val result = mutableListOf<IntRange>()
        sorted.forEach { day ->
            val last = result.lastOrNull()
            if (last != null && last.last + 1 == day) result[result.lastIndex] = last.first..day else result += day..day
        }
        return result
    }
}
