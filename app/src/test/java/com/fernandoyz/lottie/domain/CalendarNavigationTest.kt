package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.MenstruationRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** CALENDAR_VIEW §6. Synthetic data only. */
class CalendarNavigationTest {

    private val today = LocalDate.of(2026, 6, 15)

    @Test
    fun `months go from the first menstruation to 12 months after today`() {
        val months = CalendarNavigation.months(listOf(MenstruationRecord(1, LocalDate.of(2025, 11, 3), LocalDate.of(2025, 11, 7))), today)

        assertEquals(YearMonth.of(2025, 11), months.first())
        assertEquals(YearMonth.of(2027, 6), months.last())
        assertEquals(20, months.size)
    }

    @Test
    fun `without records they start one year back`() {
        assertEquals(YearMonth.of(2025, 6), CalendarNavigation.months(emptyList(), today).first())
    }

    // past-periods S1: no lower bound; months loaded earlier stay before the start.
    @Test
    fun `months loaded earlier come before the first menstruation`() {
        val records = listOf(MenstruationRecord(1, LocalDate.of(2025, 11, 3), LocalDate.of(2025, 11, 7)))

        val months = CalendarNavigation.months(records, today, loadedFrom = YearMonth.of(2010, 11))

        assertEquals(YearMonth.of(2010, 11), months.first())
        assertEquals(YearMonth.of(2027, 6), months.last())
        assertEquals(20 + 15 * 12, months.size)
    }

    @Test
    fun `an earlier menstruation wins over the loaded start`() {
        val records = listOf(MenstruationRecord(1, LocalDate.of(2009, 2, 3), LocalDate.of(2009, 2, 7)))

        assertEquals(YearMonth.of(2009, 2), CalendarNavigation.months(records, today, loadedFrom = YearMonth.of(2010, 11)).first())
    }

    @Test
    fun `loading earlier goes one year before the current start`() {
        val records = listOf(MenstruationRecord(1, LocalDate.of(2025, 11, 3), LocalDate.of(2025, 11, 7)))

        assertEquals(YearMonth.of(2024, 11), CalendarNavigation.earlierStart(records, today, loadedFrom = null))
        assertEquals(YearMonth.of(2009, 11), CalendarNavigation.earlierStart(records, today, loadedFrom = YearMonth.of(2010, 11)))
    }

    @Test
    fun `the today button points where today is`() {
        assertEquals(TodayDirection.Up, CalendarNavigation.todayDirection(firstVisible = 10, lastVisible = 11, todayIndex = 4))
        assertEquals(TodayDirection.Down, CalendarNavigation.todayDirection(firstVisible = 1, lastVisible = 2, todayIndex = 4))
        assertNull(CalendarNavigation.todayDirection(firstVisible = 3, lastVisible = 5, todayIndex = 4))
    }

    @Test
    fun `a month is described by its menstruation day ranges`() {
        val month = YearMonth.of(2026, 3)
        val marks = mapOf(
            month.atDay(3) to DayMark.Registered, month.atDay(4) to DayMark.Registered, month.atDay(5) to DayMark.Upcoming,
            month.atDay(20) to DayMark.Estimated, month.atDay(21) to DayMark.Estimated,
        )

        val summary = CalendarNavigation.describe(marks)

        assertEquals(listOf(3..5), summary.registered)
        assertEquals(listOf(20..21), summary.estimated)
    }
}
