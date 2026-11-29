package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.MenstruationRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** PREDICTIONS §6. Synthetic data only; never real user data. */
class PeriodLutealLengthTest {

    private fun day(month: Int, dayOfMonth: Int) = LocalDate.of(2026, month, dayOfMonth)

    // 28-day cycles, menstruations of 5 days: next start 27/07, mean period 5.
    private val records = listOf(MenstruationRecord(1, day(6, 1), day(6, 5)), MenstruationRecord(2, day(6, 29), day(7, 3)))
    private val today = day(7, 10)

    private fun estimate(adjustments: PredictionAdjustments = PredictionAdjustments()) =
        PeriodEstimation.estimate(records, null, today, adjustments)!!

    @Test
    fun `empty values keep today's estimate`() {
        val usual = estimate()

        assertEquals(day(7, 27), usual.start)
        assertEquals(day(7, 31), usual.end)
        assertEquals(CyclePhase.Ovulation, CyclePhases.dayInfo(day(7, 13), records, usual, today)?.phase)
    }

    @Test
    fun `a manual menstruation length sets the estimated end and the filled days`() {
        val adjusted = estimate(PredictionAdjustments(periodDays = 8))

        assertEquals(day(8, 3), adjusted.end)
        assertEquals(8, CycleStatistics.periodLengthDays(records, today, manual = 8))
        assertEquals(5, CycleStatistics.periodLengthDays(records, today))
    }

    @Test
    fun `a manual luteal phase moves the ovulation and the fertile window`() {
        val adjusted = estimate(PredictionAdjustments(lutealDays = 11))

        // Next start 27/07 − 11 days.
        assertEquals(CyclePhase.Ovulation, CyclePhases.dayInfo(day(7, 16), records, adjusted, today)?.phase)
        assertTrue(CyclePhases.dayInfo(day(7, 11), records, adjusted, today)!!.inFertileWindow)
        // Past cycles follow it too: June ovulation on 29/06 − 11 = 18/06.
        assertEquals(CyclePhase.Ovulation, CyclePhases.dayInfo(day(6, 18), records, adjusted, today)?.phase)
        // And the calendar's ovulation days.
        assertTrue(day(7, 16) in CyclePhases.ovulationDays(java.time.YearMonth.of(2026, 7), records, adjusted, today))
    }

    @Test
    fun `the lengths are checked against their ranges and the cycle`() {
        assertEquals(LengthValidation.Valid(5), SetupValidation.validatePeriodLength("5", cycleDays = 28))
        assertEquals(LengthValidation.OutOfRange, SetupValidation.validatePeriodLength("13", cycleDays = 28))
        assertEquals(LengthValidation.NotShorterThanCycle, SetupValidation.validatePeriodLength("10", cycleDays = 10))
        assertEquals(LengthValidation.NotAWholeNumber, SetupValidation.validatePeriodLength("5,5", cycleDays = 28))
        assertEquals(LengthValidation.Valid(12), SetupValidation.validateLutealLength("12"))
        assertEquals(LengthValidation.OutOfRange, SetupValidation.validateLutealLength("7"))
        assertEquals(LengthValidation.OutOfRange, SetupValidation.validateLutealLength("18"))
    }
}
