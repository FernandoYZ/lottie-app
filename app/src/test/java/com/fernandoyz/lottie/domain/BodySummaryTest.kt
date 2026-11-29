package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** CYCLE_SUMMARY §4. Synthetic data only; never real user data. */
class BodySummaryTest {

    private fun day(month: Int, dayOfMonth: Int) = LocalDate.of(2026, month, dayOfMonth)
    private val today = day(7, 10)

    // Past cycle 01/06 - 28/06: menstrual 01-05, follicular 06-14, ovulation 15, luteal 16-28.
    private val records = listOf(MenstruationRecord(1, day(6, 1), day(6, 5)), MenstruationRecord(2, day(6, 29), day(7, 2)))
    private val estimate = PeriodEstimation.estimate(records, null, today)
    private val june = CycleHistory.cycles(records, estimate, today).last()

    private val logs = listOf(
        DailyLog(day(6, 2), temperatureHundredthsC = 3640, weightTenthsKg = 654, waterMl = 1000),
        DailyLog(day(6, 10), temperatureHundredthsC = 3655, waterMl = 1750),
        DailyLog(day(6, 20), temperatureHundredthsC = 3690, weightTenthsKg = 660, waterMl = 1500),
    ).associateBy { it.date }

    private fun body(range: SummaryRange, logs: Map<LocalDate, DailyLog> = this.logs) =
        CycleSummaryStats.summarize(june, range, records, estimate, logs, today).body

    @Test
    fun `temperature goes from the lowest to the highest value`() {
        val body = body(SummaryRange.WholeCycle)

        assertEquals(3640..3690, body.temperatureRange)
        assertEquals(28, body.temperatures.size)
        assertEquals(3655, body.temperatures[9])
        assertNull(body.temperatures[2])
    }

    @Test
    fun `weight keeps the first and last values`() {
        val body = body(SummaryRange.WholeCycle)

        assertEquals(654, body.firstWeight)
        assertEquals(660, body.lastWeight)
    }

    @Test
    fun `water averages the logged days, to a tenth of a litre`() {
        val body = body(SummaryRange.WholeCycle)

        // (1000 + 1750 + 1500) / 3 = 1416,7 ml → 1,4 L.
        assertEquals(1400, body.waterAverageMl)
        assertEquals(3, body.waterDays)
    }

    @Test
    fun `each phase only looks at its own days`() {
        val luteal = body(SummaryRange.Luteal)

        assertEquals(3690..3690, luteal.temperatureRange)
        assertEquals(660, luteal.firstWeight)
        assertEquals(1, luteal.waterDays)
    }

    @Test
    fun `without values the sections have nothing to show`() {
        val body = body(SummaryRange.WholeCycle, emptyMap())

        assertNull(body.temperatureRange)
        assertNull(body.firstWeight)
        assertNull(body.waterAverageMl)
    }
}
