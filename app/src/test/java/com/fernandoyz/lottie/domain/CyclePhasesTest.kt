package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.MenstruationRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** Synthetic dates only; never real user data. */
class CyclePhasesTest {

    private fun day(month: Int, dayOfMonth: Int) = LocalDate.of(2026, month, dayOfMonth)
    private val today = day(7, 10)

    // 28-day cycle, 5 + 4 days of bleeding.
    private val june = MenstruationRecord(1, day(6, 1), day(6, 5))
    private val july = MenstruationRecord(2, day(6, 29), day(7, 2))
    private val records = listOf(july, june)
    private val estimate = PeriodEstimation.estimate(records, manualCycleLengthDays = null, today = today) // 27/07 - 31/07

    private fun info(date: LocalDate, list: List<MenstruationRecord> = records) =
        CyclePhases.dayInfo(date, list, PeriodEstimation.estimate(list, null, today), today)

    @Test
    fun `marked days are menstrual and count the cycle day from the start`() =
        assertEquals(CycleDayInfo(cycleDay = 3, phase = CyclePhase.Menstrual, basedOnEstimate = false, pregnancyChance = PregnancyChance.Low), info(day(6, 3)))

    @Test
    fun `ovulation is 14 days before the next real start`() =
        assertEquals(CycleDayInfo(15, CyclePhase.Ovulation, basedOnEstimate = false, inFertileWindow = true, pregnancyChance = PregnancyChance.High), info(day(6, 15)))

    @Test
    fun `days between menstruation and ovulation are follicular, after it luteal`() {
        assertEquals(CyclePhase.Follicular, info(day(6, 10))?.phase)
        assertEquals(CyclePhase.Luteal, info(day(6, 20))?.phase)
        assertEquals(CyclePhase.Luteal, info(day(6, 28))?.phase)
    }

    @Test
    fun `the current cycle uses the estimated next start`() =
        assertEquals(CycleDayInfo(15, CyclePhase.Ovulation, basedOnEstimate = true, inFertileWindow = true, pregnancyChance = PregnancyChance.High), info(day(7, 13)))

    @Test
    fun `cycles after the estimate repeat the estimated length`() {
        // Estimated cycle starting 27/07: menstruation 27/07 - 31/07, next start 24/08, ovulation 10/08.
        assertEquals(CycleDayInfo(7, CyclePhase.Follicular, basedOnEstimate = true, pregnancyChance = PregnancyChance.Low), info(day(8, 2)))
        assertEquals(CyclePhase.Menstrual, info(day(7, 29))?.phase)
        assertEquals(CyclePhase.Ovulation, info(day(8, 10))?.phase)
    }

    @Test
    fun `days before the first record have no cycle information`() = assertNull(info(day(5, 20)))

    @Test
    fun `no phase outside menstruation when the ovulation falls inside it`() {
        val short = listOf(MenstruationRecord(2, day(6, 15), day(6, 18)), MenstruationRecord(1, day(6, 1), day(6, 6)))

        assertEquals(CycleDayInfo(10, phase = null, basedOnEstimate = false), info(day(6, 10), short))
        assertEquals(CyclePhase.Menstrual, info(day(6, 3), short)?.phase)
    }

    /** pregnancy-chance: high on ovulation and the 2 days before, medium around it, low otherwise (June ovulation: 15/06). */
    @Test
    fun `the chance of pregnancy peaks on the ovulation and the two days before`() {
        assertEquals(PregnancyChance.Low, info(day(6, 3))?.pregnancyChance)
        assertEquals(PregnancyChance.Low, info(day(6, 9))?.pregnancyChance)
        assertEquals(PregnancyChance.Medium, info(day(6, 10))?.pregnancyChance)
        assertEquals(PregnancyChance.Medium, info(day(6, 12))?.pregnancyChance)
        assertEquals(PregnancyChance.High, info(day(6, 13))?.pregnancyChance)
        assertEquals(PregnancyChance.High, info(day(6, 15))?.pregnancyChance)
        assertEquals(PregnancyChance.Medium, info(day(6, 16))?.pregnancyChance)
        assertEquals(PregnancyChance.Low, info(day(6, 17))?.pregnancyChance)
    }

    @Test
    fun `no chance of pregnancy is given when the ovulation cannot be estimated`() {
        val short = listOf(MenstruationRecord(2, day(6, 15), day(6, 18)), MenstruationRecord(1, day(6, 1), day(6, 6)))

        assertNull(info(day(6, 3), short)?.pregnancyChance)
        assertNull(info(day(6, 10), short)?.pregnancyChance)
    }

    @Test
    fun `the fertile window is the five days before ovulation and the ovulation day`() {
        assertEquals(false, info(day(6, 9))?.inFertileWindow)
        assertEquals(true, info(day(6, 10))?.inFertileWindow)
        assertEquals(true, info(day(6, 15))?.inFertileWindow)
        assertEquals(false, info(day(6, 16))?.inFertileWindow)
        assertEquals(CyclePhase.Follicular, info(day(6, 12))?.phase)
    }

    @Test
    fun `fertile days of a month include real and estimated cycles`() {
        assertEquals((10..15).map { day(6, it) }.toSet(), CyclePhases.fertileDays(YearMonth.of(2026, 6), records, estimate, today))
        assertEquals((8..13).map { day(7, it) }.toSet(), CyclePhases.fertileDays(YearMonth.of(2026, 7), records, estimate, today))
    }

    @Test
    fun `ovulation days of a month include real and estimated cycles`() {
        assertEquals(setOf(day(6, 15)), CyclePhases.ovulationDays(YearMonth.of(2026, 6), records, estimate, today))
        assertEquals(setOf(day(7, 13)), CyclePhases.ovulationDays(YearMonth.of(2026, 7), records, estimate, today))
    }

    @Test
    fun `later estimated cycles show their ovulation and fertile window`() {
        // Estimated starts 27/07, 24/08 and 21/09: the cycle of 24/08 ovulates on 07/09. The cycle of 21/09 starts its window on 30/09.
        assertEquals(setOf(day(9, 7)), CyclePhases.ovulationDays(YearMonth.of(2026, 9), records, estimate, today))
        assertEquals((2..7).map { day(9, it) }.toSet() + day(9, 30), CyclePhases.fertileDays(YearMonth.of(2026, 9), records, estimate, today))
    }

    @Test
    fun `phases of a month are known for every day with cycle data`() {
        val phases = CyclePhases.phasesFor(YearMonth.of(2026, 6), records, estimate, today)

        assertEquals(CyclePhase.Menstrual, phases[day(6, 1)])
        assertEquals(CyclePhase.Follicular, phases[day(6, 10)])
        assertEquals(CyclePhase.Ovulation, phases[day(6, 15)])
        assertEquals(CyclePhase.Luteal, phases[day(6, 20)])
        assertEquals(emptyMap<LocalDate, CyclePhase>(), CyclePhases.phasesFor(YearMonth.of(2026, 5), records, estimate, today))
    }

    // contraception S4: a method that suppresses ovulation hides every ovulation-based estimate.
    private val noOvulation = estimate!!.copy(ovulationEstimated = false)

    @Test
    fun `without an estimated ovulation no phase, fertile window or chance is given outside menstruation`() {
        listOf(day(6, 10), day(6, 15), day(6, 20), day(7, 10), day(7, 20), day(8, 10)).forEach { date ->
            val info = CyclePhases.dayInfo(date, records, noOvulation, today)!!
            assertNull("$date", info.phase)
            assertEquals("$date", false, info.inFertileWindow)
            assertNull("$date", info.pregnancyChance)
            assertEquals("$date", true, info.ovulationHidden)
        }
        assertEquals(emptySet<LocalDate>(), CyclePhases.ovulationDays(YearMonth.of(2026, 6), records, noOvulation, today))
        assertEquals(emptySet<LocalDate>(), CyclePhases.fertileDays(YearMonth.of(2026, 8), records, noOvulation, today))
        assertNull(CyclePhases.cycleSpan(day(7, 10), records, noOvulation, today)?.ovulation)
    }

    @Test
    fun `without an estimated ovulation menstruation, cycle day and estimate stay`() {
        val marked = CyclePhases.dayInfo(day(6, 3), records, noOvulation, today)!!
        assertEquals(CyclePhase.Menstrual, marked.phase)
        assertEquals(3, marked.cycleDay)
        assertNull(marked.pregnancyChance)
        // The estimated menstruation 27/07 - 31/07 is still menstrual.
        assertEquals(CyclePhase.Menstrual, CyclePhases.dayInfo(day(7, 28), records, noOvulation, today)?.phase)
        assertEquals(CyclePhase.Menstrual, CyclePhases.phasesFor(YearMonth.of(2026, 7), records, noOvulation, today)[day(7, 27)])
        assertEquals(false, CyclePhases.dayInfo(day(6, 10), records, estimate, today)!!.ovulationHidden)
    }
}
