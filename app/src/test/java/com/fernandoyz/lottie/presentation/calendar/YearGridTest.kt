package com.fernandoyz.lottie.presentation.calendar

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.YearMonth

class YearGridTest {

    // Round numbers: each column is 100 wide, so a day cell is (100 - 2 * 4) / 7 wide.
    private val metrics = YearGridMetrics(
        width = 324f,
        header = 30f,
        gap = 12f,
        padding = 4f,
        title = 20f,
        titleGap = 2f,
        weekGap = 2f,
    )
    private val cell = 92f / 7

    @Test
    fun weekRowsCountTheLeadingBlanksOfAMondayFirstWeek() {
        assertEquals(5, YearGrid.weekRows(YearMonth.of(2026, 1))) // Thursday 1st, 31 days
        assertEquals(4, YearGrid.weekRows(YearMonth.of(2027, 2))) // Monday 1st, 28 days
        assertEquals(6, YearGrid.weekRows(YearMonth.of(2026, 3))) // Sunday 1st, 31 days
    }

    @Test
    fun januaryIsTheFirstColumnOfTheFirstRow() {
        val centre = YearGrid.centre(YearMonth.of(2026, 1), metrics)

        assertEquals(50f, centre.first, 0.01f)
        assertEquals(30f + 12f + miniHeight(5) / 2, centre.second, 0.01f)
    }

    @Test
    fun juneSitsInTheLastColumnUnderTheTallestMonthOfTheFirstRow() {
        // Row 1 (Jan-Mar 2026) is as tall as March, which needs six weeks.
        val centre = YearGrid.centre(YearMonth.of(2026, 6), metrics)

        assertEquals(2 * 112f + 50f, centre.first, 0.01f)
        assertEquals(30f + 12f + miniHeight(6) + 12f + miniHeight(5) / 2, centre.second, 0.01f)
    }

    @Test
    fun thePivotIsAFractionOfTheViewportShiftedByTheYearPosition() {
        val pivot = YearGrid.pivot(YearMonth.of(2026, 1), metrics, yearTop = 100f, viewportHeight = 1000f)

        assertEquals(50f / 324f, pivot.pivotFractionX, 0.0001f)
        assertEquals((100f + 30f + 12f + miniHeight(5) / 2) / 1000f, pivot.pivotFractionY, 0.0001f)
    }

    @Test
    fun anEmptyViewportFallsBackToTheCentre() {
        val pivot = YearGrid.pivot(YearMonth.of(2026, 1), metrics, yearTop = 0f, viewportHeight = 0f)

        assertEquals(0.5f, pivot.pivotFractionX, 0f)
        assertEquals(0.5f, pivot.pivotFractionY, 0f)
    }

    private fun miniHeight(weeks: Int) = 4f + 20f + 2f + weeks * cell + (weeks - 1) * 2f + 4f
}
