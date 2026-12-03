package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.MenstruationRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** HOME §3-§5. Synthetic dates only; never real user data. */
class HomeStatusTest {

    // 01/06 - 04/06 with a 28 day cycle: next start 29/06, ovulation 15/06, fertile 10/06 - 15/06.
    private val record = MenstruationRecord(1, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 4))

    private fun status(today: LocalDate, records: List<MenstruationRecord> = listOf(record)): HomeStatus =
        HomeStatus.of(records, PeriodEstimation.estimate(records, manualCycleLengthDays = null, today = today), today)

    @Test
    fun `without records asks to register`() {
        val status = status(LocalDate.of(2026, 6, 10), records = emptyList())

        assertEquals(HomeHeadline.NoRecords, status.headline)
        assertNull(status.ring)
        assertEquals(HomeAction.Start, status.action)
    }

    @Test
    fun `during a menstruation counts its day and offers to finish it`() {
        val status = status(LocalDate.of(2026, 6, 3))

        assertEquals(HomeHeadline.MenstruationDay(3), status.headline)
        assertEquals(HomeAction.Finish(record), status.action)
    }

    @Test
    fun `before the ovulation counts down to it`() {
        val status = status(LocalDate.of(2026, 6, 11))

        assertEquals(HomeHeadline.OvulationIn(4), status.headline)
        assertEquals(CyclePhase.Follicular, status.phase)
        assertEquals(11, status.cycleDay)
        assertEquals(HomeAction.Start, status.action)
    }

    @Test
    fun `on the ovulation day says so`() {
        assertEquals(HomeHeadline.OvulationToday, status(LocalDate.of(2026, 6, 15)).headline)
    }

    @Test
    fun `after the ovulation counts down to the menstruation`() {
        val status = status(LocalDate.of(2026, 6, 20))

        assertEquals(HomeHeadline.PeriodIn(9), status.headline)
        assertEquals(CyclePhase.Luteal, status.phase)
    }

    @Test
    fun `on the estimated start says so without a phase`() {
        val status = status(LocalDate.of(2026, 6, 29))

        assertEquals(HomeHeadline.PeriodToday, status.headline)
        assertEquals(29, status.cycleDay)
        assertNull(status.phase)
    }

    @Test
    fun `after the estimated start without a new menstruation is a delay`() {
        val status = status(LocalDate.of(2026, 7, 2))

        assertEquals(HomeHeadline.Delay(3), status.headline)
        assertTrue(status.ring!!.delayed)
        assertEquals(32, status.cycleDay)
        assertNull(status.phase)
        assertNull(status.nextFertileWindow)
    }

    @Test
    fun `too short cycle without ovulation counts down to the menstruation`() {
        // 01/06 - 20/06 with a 28 day cycle: the ovulation would fall inside the menstruation.
        val long = MenstruationRecord(1, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 20))

        val status = status(LocalDate.of(2026, 6, 22), records = listOf(long))

        assertEquals(HomeHeadline.PeriodIn(7), status.headline)
        assertNull(status.nextFertileWindow)
        assertEquals(listOf(RingKind.Menstrual, RingKind.Other), status.ring!!.segments.map { it.kind })
    }

    @Test
    fun `ring splits the cycle by phase and marks today`() {
        val ring = status(LocalDate.of(2026, 6, 11)).ring!!

        assertEquals(28, ring.lengthDays)
        assertEquals(10, ring.todayIndex)
        assertEquals(
            listOf(
                RingSegment(RingKind.Menstrual, firstDay = 0, days = 4),
                RingSegment(RingKind.Follicular, firstDay = 4, days = 5),
                RingSegment(RingKind.Fertile, firstDay = 9, days = 6),
                RingSegment(RingKind.Luteal, firstDay = 15, days = 13),
            ),
            ring.segments,
        )
    }

    @Test
    fun `next fertile window is the current one until it ends`() {
        val window = status(LocalDate.of(2026, 6, 15)).nextFertileWindow

        assertEquals(LocalDate.of(2026, 6, 10) to LocalDate.of(2026, 6, 15), window)
    }

    @Test
    fun `next fertile window moves to the next cycle after the current one ends`() {
        // Next cycle starts 29/06: ovulation 13/07, fertile 08/07 - 13/07.
        val window = status(LocalDate.of(2026, 6, 20)).nextFertileWindow

        assertEquals(LocalDate.of(2026, 7, 8) to LocalDate.of(2026, 7, 13), window)
    }

    @Test
    fun `a menstruation whose last marked day is today offers to edit it`() {
        val status = status(LocalDate.of(2026, 6, 4))

        assertEquals(HomeAction.Edit, status.action)
    }

    @Test
    fun `a menstruation without end date still offers to finish it`() {
        val open = MenstruationRecord(1, LocalDate.of(2026, 6, 1), null)

        assertEquals(HomeAction.Finish(open), status(LocalDate.of(2026, 6, 4), records = listOf(open)).action)
    }

    @Test
    fun `knows the cycle length and the days to the next menstruation`() {
        val status = status(LocalDate.of(2026, 6, 11))

        assertEquals(28, status.cycleLengthDays)
        assertEquals(18, status.daysToNextPeriod)
        assertEquals(0, status(LocalDate.of(2026, 6, 29)).daysToNextPeriod)
    }

    @Test
    fun `during a delay there is no cycle length nor countdown`() {
        val status = status(LocalDate.of(2026, 7, 2))

        assertNull(status.cycleLengthDays)
        assertNull(status.daysToNextPeriod)
    }

    // home-day-focus: another day of the week strip, seen from that day. Today is 11/06.
    private val today = LocalDate.of(2026, 6, 11)

    private fun focus(date: LocalDate): HomeStatus =
        HomeStatus.forDay(listOf(record), PeriodEstimation.estimate(listOf(record), manualCycleLengthDays = null, today = today), date, today)

    @Test
    fun `a focused day before the ovulation counts down to it from that day`() {
        val status = focus(LocalDate.of(2026, 6, 13))

        assertEquals(HomeHeadline.OvulationIn(2), status.headline)
        assertEquals(13, status.cycleDay)
        assertEquals(28, status.cycleLengthDays)
        assertEquals(12, status.ring?.todayIndex)
        assertEquals(CyclePhase.Follicular, status.phase)
        assertEquals(PregnancyChance.High, status.pregnancyChance)
    }

    @Test
    fun `a focused ovulation day does not say today`() {
        assertEquals(HomeHeadline.OvulationDay, focus(LocalDate.of(2026, 6, 15)).headline)
    }

    @Test
    fun `a focused day after the ovulation counts down to the next menstruation`() {
        val status = focus(LocalDate.of(2026, 6, 20))

        assertEquals(HomeHeadline.PeriodIn(9), status.headline)
        assertEquals(CyclePhase.Luteal, status.phase)
        assertEquals(PregnancyChance.Low, status.pregnancyChance)
    }

    @Test
    fun `a focused past menstruation day counts its day`() {
        assertEquals(HomeHeadline.MenstruationDay(2), focus(LocalDate.of(2026, 6, 2)).headline)
    }

    @Test
    fun `a focused day of the next estimated cycle uses that cycle`() {
        val status = focus(LocalDate.of(2026, 6, 30))

        assertEquals(HomeHeadline.MenstruationDay(2), status.headline)
        assertEquals(1, status.ring?.todayIndex)
        assertEquals(2, status.cycleDay)
    }

    @Test
    fun `focusing today is the same as today`() {
        assertEquals(status(today), focus(today))
    }

    @Test
    fun `a focused day before the first record has no data`() {
        val status = focus(LocalDate.of(2026, 5, 25))

        assertEquals(HomeHeadline.NoData, status.headline)
        assertNull(status.ring)
        assertNull(status.pregnancyChance)
    }

    // Delay: the estimated start was 29/06 and today is 02/07 with no new menstruation (delay 3).
    private val delayedToday = LocalDate.of(2026, 7, 2)

    private fun focusDuringDelay(date: LocalDate): HomeStatus =
        HomeStatus.forDay(
            listOf(record),
            PeriodEstimation.estimate(listOf(record), manualCycleLengthDays = null, today = delayedToday),
            date,
            delayedToday,
        )

    @Test
    fun `during a delay a focused later day keeps counting the delay`() {
        val status = focusDuringDelay(LocalDate.of(2026, 7, 3))

        assertEquals(HomeHeadline.Delay(4), status.headline)
        assertTrue(status.ring!!.delayed)
        assertEquals(33, status.cycleDay)
        assertNull(status.phase)
        assertNull(status.pregnancyChance)
        assertNull(status.cycleLengthDays)
        assertEquals(HomeHeadline.Delay(5), focusDuringDelay(LocalDate.of(2026, 7, 4)).headline)
    }

    @Test
    fun `during a delay a focused day after the estimated start is a delay too`() {
        assertEquals(HomeHeadline.Delay(1), focusDuringDelay(LocalDate.of(2026, 6, 30)).headline)
    }

    @Test
    fun `during a delay a focused day of the current cycle keeps its phase`() {
        val status = focusDuringDelay(LocalDate.of(2026, 6, 20))

        assertEquals(HomeHeadline.PeriodIn(9), status.headline)
        assertEquals(CyclePhase.Luteal, status.phase)
    }

    // contraception S4: with a method that suppresses ovulation, Home keeps only the menstruation.
    private fun suppressed(today: LocalDate, date: LocalDate = today): HomeStatus {
        val estimate = PeriodEstimation.estimate(listOf(record), manualCycleLengthDays = null, today = today)!!.copy(ovulationEstimated = false)
        return HomeStatus.forDay(listOf(record), estimate, date, today)
    }

    @Test
    fun `without an estimated ovulation Home counts down to the period with no fertile window or chance`() {
        val status = suppressed(LocalDate.of(2026, 6, 11))

        assertEquals(HomeHeadline.PeriodIn(18), status.headline)
        assertNull(status.phase)
        assertNull(status.pregnancyChance)
        assertNull(status.nextFertileWindow)
        assertEquals(setOf(RingKind.Menstrual, RingKind.Other), status.ring!!.segments.map { it.kind }.toSet())
        // On the would-be ovulation day there is no ovulation headline either, from today or focused.
        assertEquals(HomeHeadline.PeriodIn(14), suppressed(LocalDate.of(2026, 6, 15)).headline)
        assertEquals(HomeHeadline.PeriodIn(14), suppressed(LocalDate.of(2026, 6, 11), LocalDate.of(2026, 6, 15)).headline)
    }

    @Test
    fun `without an estimated ovulation the menstruation and next period stay`() {
        val during = suppressed(LocalDate.of(2026, 6, 3))
        assertEquals(HomeHeadline.MenstruationDay(3), during.headline)
        assertEquals(CyclePhase.Menstrual, during.phase)
        assertEquals(HomeAction.Finish(record), during.action)
        assertEquals(26, during.daysToNextPeriod)
        assertEquals(HomeHeadline.PeriodToday, suppressed(LocalDate.of(2026, 6, 29)).headline)
    }
}
