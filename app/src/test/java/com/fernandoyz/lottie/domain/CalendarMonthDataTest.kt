package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.MenstruationRecord
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/**
 * Smooth UI S2: the calendar computes every month in one pass. It must give exactly what the
 * per-month functions give, so the calendar does not change.
 */
class CalendarMonthDataTest {

    private val today = LocalDate.of(2026, 6, 15)
    private val months = (0L until 30L).map { YearMonth.of(2025, 9).plusMonths(it) }

    private fun record(id: Long, start: String, end: String) = MenstruationRecord(id, LocalDate.parse(start), LocalDate.parse(end))

    private fun assertSameAsPerMonth(records: List<MenstruationRecord>, estimate: PeriodEstimate?) {
        val data = CalendarMonthData.build(months, records, estimate, today)

        assertEquals(months.toSet(), data.keys)
        months.forEach { month ->
            val expectedCycleDays = (1..month.lengthOfMonth()).map(month::atDay)
                .mapNotNull { date -> CyclePhases.dayInfo(date, records, estimate, today)?.let { date to it.cycleDay } }
                .toMap()
            val month_ = data.getValue(month)
            assertEquals("marks $month", CalendarMarks.marksFor(month, records, estimate, today), month_.marks)
            assertEquals("phases $month", CyclePhases.phasesFor(month, records, estimate, today), month_.phases)
            assertEquals("cycle days $month", expectedCycleDays, month_.cycleDays)
            assertEquals("ovulation $month", CyclePhases.ovulationDays(month, records, estimate, today), month_.ovulationDays)
            assertEquals("fertile $month", CyclePhases.fertileDays(month, records, estimate, today), month_.fertileDays)
        }
    }

    @Test
    fun noRecords() = assertSameAsPerMonth(emptyList(), null)

    @Test
    fun oneRecordWithItsEstimate() {
        val records = listOf(record(1, "2026-06-01", "2026-06-05"))
        assertSameAsPerMonth(records, PeriodEstimation.estimate(records, null, today))
    }

    @Test
    fun severalUnsortedRecordsWithAnUpcomingOne() {
        val records = listOf(
            record(3, "2026-06-12", "2026-06-17"),
            record(1, "2025-09-01", "2025-09-05"),
            record(2, "2026-03-03", "2026-03-07"),
            record(4, "2026-04-02", "2026-04-06"),
        )
        assertSameAsPerMonth(records, PeriodEstimation.estimate(records, null, today))
    }

    @Test
    fun manualLengthsAndAShortCycle() {
        val records = listOf(
            record(1, "2026-05-01", "2026-05-07"),
            record(2, "2026-05-15", "2026-05-20"),
        )
        val adjustments = PredictionAdjustments(periodDays = 7, lutealDays = 12)
        assertSameAsPerMonth(records, PeriodEstimation.estimate(records, 30, today, adjustments))
    }

    @Test
    fun lateEstimateInThePast() {
        val records = listOf(record(1, "2026-04-01", "2026-04-05"))
        assertSameAsPerMonth(records, PeriodEstimation.estimate(records, 28, today))
    }
}
