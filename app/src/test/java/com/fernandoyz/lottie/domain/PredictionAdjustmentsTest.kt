package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.MenstruationRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** PREDICTIONS §5. Synthetic data only; never real user data. */
class PredictionAdjustmentsTest {

    private fun day(month: Int, dayOfMonth: Int) = LocalDate.of(2026, month, dayOfMonth)

    // Cycles of 28, 40 (atypical) and 28 days; menstruations of 5, 10 (atypical) and 5 days.
    private val april = MenstruationRecord(1, day(4, 1), day(4, 5))
    private val april29 = MenstruationRecord(2, day(4, 29), day(5, 8))
    private val june = MenstruationRecord(3, day(6, 8), day(6, 12))
    private val july = MenstruationRecord(4, day(7, 6), day(7, 10))
    private val records = listOf(april, april29, june, july)

    // Without adjustments: mean cycle (28 + 40 + 28) / 3 = 32, next start 07/08; mean period (5 + 10 + 5 + 5) / 4 = 6.
    private val today = day(8, 9)

    private fun estimate(adjustments: PredictionAdjustments = PredictionAdjustments(), list: List<MenstruationRecord> = records) =
        PeriodEstimation.estimate(list, manualCycleLengthDays = null, today = today, adjustments = adjustments)

    @Test
    fun `an excluded cycle counts neither for the cycle length nor for the period length`() {
        val excluded = setOf(april29.id)

        assertEquals(28, CycleStatistics.averageCycleLengthDays(records, excluded))
        assertEquals(5, CycleStatistics.averagePeriodLengthDays(records, today, excluded))
        val adjusted = estimate(PredictionAdjustments(excludedRecordIds = excluded))!!
        assertEquals(day(8, 3), adjusted.start)
        assertEquals(day(8, 7), adjusted.end)
    }

    @Test
    fun `the current cycle cannot be excluded`() {
        assertEquals(6, CycleStatistics.averagePeriodLengthDays(records, today, setOf(july.id)))
        assertEquals(32, CycleStatistics.averageCycleLengthDays(records, setOf(july.id)))
    }

    @Test
    fun `with every cycle excluded the defaults apply, or the manual length`() {
        val all = PredictionAdjustments(excludedRecordIds = setOf(april.id, april29.id, june.id))

        val adjusted = estimate(all)!!
        assertEquals(day(7, 6).plusDays(28), adjusted.start)
        assertTrue(adjusted.isApproximate)
        assertEquals(day(7, 6).plusDays(30), PeriodEstimation.estimate(records, 30, today, all)!!.start)
    }

    @Test
    fun `a delay moves the estimated start and what follows from it`() {
        val delay = PredictionAdjustments(delay = PredictionDelay(latestStart = july.startDate, start = day(8, 10)))

        val adjusted = estimate(delay)!!
        assertEquals(day(8, 10), adjusted.start)
        assertEquals(day(8, 15), adjusted.end)
        assertFalse(adjusted.isPast)
        // Phases follow the new start: ovulation 14 days before it.
        assertEquals(CyclePhase.Ovulation, CyclePhases.dayInfo(day(7, 27), records, adjusted, today)?.phase)
        // Later cycles keep the normal 32 days instead of drifting by the delay again.
        assertEquals(day(9, 11), PeriodEstimation.upcoming(records, adjusted, today)[1].start)
        assertEquals(1, CyclePhases.dayInfo(day(9, 11), records, adjusted, today)?.cycleDay)
    }

    @Test
    fun `a new menstruation ends the delay`() {
        val august = MenstruationRecord(5, day(8, 9), null)
        val delay = PredictionAdjustments(delay = PredictionDelay(latestStart = july.startDate, start = day(8, 10)))

        assertEquals(day(8, 9).plusDays(33), estimate(delay, records + august)!!.start)
    }

    @Test
    fun `a delay never moves the estimate earlier`() {
        val delay = PredictionAdjustments(delay = PredictionDelay(latestStart = july.startDate, start = day(8, 1)))

        assertEquals(day(8, 7), estimate(delay)!!.start)
    }

    @Test
    fun `the period start reminder follows the delay`() {
        val delay = PredictionAdjustments(delay = PredictionDelay(latestStart = july.startDate, start = day(8, 10)))
        fun due(date: LocalDate) = ReminderRules.due(setOf(Reminder.PeriodStart), records, null, loggedToday = true, today = date, adjustments = delay)

        assertEquals(setOf(Reminder.PeriodStart), due(day(8, 10)))
        assertEquals(emptySet<Reminder>(), due(day(8, 7)))
    }

    @Test
    fun `without records there is still no estimate`() {
        assertNull(estimate(PredictionAdjustments(delay = PredictionDelay(day(7, 6), day(8, 10))), emptyList()))
    }
}
