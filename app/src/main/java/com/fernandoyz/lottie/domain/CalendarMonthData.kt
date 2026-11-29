package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.MenstruationRecord
import java.time.LocalDate
import java.time.YearMonth

/**
 * Everything the calendar draws for one month (smooth-ui S2). Built for all months at once when the data
 * changes, so scrolling only reads it.
 */
data class CalendarMonthData(
    val marks: Map<LocalDate, DayMark>,
    val phases: Map<LocalDate, CyclePhase>,
    /** Cycle day of each day with cycle data, same calculation as the day detail (CALENDAR_VIEW §4). */
    val cycleDays: Map<LocalDate, Int>,
    val ovulationDays: Set<LocalDate>,
    val fertileDays: Set<LocalDate>,
) {
    companion object {
        /** Same results as [CalendarMarks.marksFor] and the [CyclePhases] month functions, sorting the records once. */
        fun build(
            months: Collection<YearMonth>,
            records: List<MenstruationRecord>,
            estimate: PeriodEstimate?,
            today: LocalDate,
        ): Map<YearMonth, CalendarMonthData> {
            val sorted = records.sortedBy { it.startDate }
            val upcoming = PeriodEstimation.upcoming(records, estimate, today)
            val (ovulation, fertile) = CyclePhases.calendarOvulationAndFertileDays(sorted, upcoming, estimate, today)
            val ovulationByMonth = ovulation.groupBy(YearMonth::from)
            val fertileByMonth = fertile.groupBy(YearMonth::from)
            return months.associateWith { month ->
                val infos = (1..month.lengthOfMonth()).map(month::atDay)
                    .mapNotNull { date -> CyclePhases.dayInfoSorted(date, sorted, estimate, today)?.let { date to it } }
                CalendarMonthData(
                    marks = CalendarMarks.marksFor(month, records, estimate, today, upcoming),
                    phases = infos.mapNotNull { (date, info) -> info.phase?.let { date to it } }.toMap(),
                    cycleDays = infos.associate { (date, info) -> date to info.cycleDay },
                    ovulationDays = ovulationByMonth[month].orEmpty().toSet(),
                    fertileDays = fertileByMonth[month].orEmpty().toSet(),
                )
            }
        }
    }
}
