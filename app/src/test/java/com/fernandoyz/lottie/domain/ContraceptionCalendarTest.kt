package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.DailyLog
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** Synthetic dates only; never real user data. */
class ContraceptionCalendarTest {

    private val today = LocalDate.of(2026, 6, 15)

    private fun marks(settings: ContraceptionSettings, vararg done: LocalDate) =
        ContraceptionCalendar.marks(settings, done.associateWith { DailyLog(it, contraception = true) }, today)

    private fun due(method: ContraceptiveMethod, event: ContraceptiveEvent) = ContraceptionMark.Due(method, event)

    @Test
    fun `the patch shows the next four weeks and nothing recalculated in the past`() {
        val method = ContraceptiveMethod.Patch
        val expected = mapOf(
            today to due(method, ContraceptiveEvent.ChangePatch),
            today.plusDays(7) to due(method, ContraceptiveEvent.ChangePatch),
            today.plusDays(14) to due(method, ContraceptiveEvent.RemovePatch),
            today.plusDays(21) to due(method, ContraceptiveEvent.NewPatch),
        )
        assertEquals(expected, marks(ContraceptionSettings(method, today.minusDays(7))))
    }

    @Test
    fun `the ring shows its next removal and insertion`() {
        val method = ContraceptiveMethod.Ring
        val expected = mapOf(
            today.plusDays(11) to due(method, ContraceptiveEvent.RemoveRing),
            today.plusDays(18) to due(method, ContraceptiveEvent.InsertRing),
        )
        assertEquals(expected, marks(ContraceptionSettings(method, today.minusDays(10))))
    }

    @Test
    fun `the combined pill shows only the new pack`() {
        val method = ContraceptiveMethod.CombinedPill
        assertEquals(
            mapOf(today.plusDays(18) to due(method, ContraceptiveEvent.StartNewPack)),
            marks(ContraceptionSettings(method, today.minusDays(10)), today.minusDays(1), today),
        )
    }

    @Test
    fun `the minipill and no method show nothing`() {
        assertEquals(emptyMap<LocalDate, ContraceptionMark>(), marks(ContraceptionSettings(ContraceptiveMethod.ProgestinPill), today))
        assertEquals(emptyMap<LocalDate, ContraceptionMark>(), marks(ContraceptionSettings(), today))
    }

    @Test
    fun `an injection counts from the last one logged and shows only the next date`() {
        val method = ContraceptiveMethod.MonthlyInjection
        val given = today.minusDays(5)
        assertEquals(
            mapOf(given to ContraceptionMark.Done, today.plusDays(25) to due(method, ContraceptiveEvent.Injection)),
            marks(ContraceptionSettings(method, today.minusDays(37)), given),
        )
    }

    @Test
    fun `an injection logged today is done and moves the next one`() {
        val method = ContraceptiveMethod.QuarterlyInjection
        assertEquals(
            mapOf(today to ContraceptionMark.Done, today.plusDays(84) to due(method, ContraceptiveEvent.Injection)),
            marks(ContraceptionSettings(method, today.minusDays(84)), today),
        )
    }

    @Test
    fun `a custom interval shows only its next date`() {
        val method = ContraceptiveMethod.Custom
        assertEquals(
            mapOf(today.plusDays(5) to due(method, ContraceptiveEvent.Custom)),
            marks(ContraceptionSettings(method, today.minusDays(5), customIntervalDays = 10)),
        )
    }

    @Test
    fun `an implant shows the day of its replacement without the notice`() {
        val method = ContraceptiveMethod.Implant
        val start = LocalDate.of(2024, 9, 1)
        assertEquals(
            mapOf(LocalDate.of(2027, 9, 1) to due(method, ContraceptiveEvent.Replacement)),
            marks(ContraceptionSettings(method, start, durationYears = 3)),
        )
    }

    @Test
    fun `days logged before the current method started are not its marks`() {
        val settings = ContraceptionSettings(ContraceptiveMethod.Iud, today.minusDays(3), durationYears = 5)
        assertEquals(setOf(today.minusDays(3).plusYears(5)), marks(settings, today.minusDays(4)).keys)
    }

    private fun overdue(method: ContraceptiveMethod, event: ContraceptiveEvent) = ContraceptionMark.Overdue(method, event)

    @Test
    fun `a missed injection stays overdue next to the following date`() {
        val method = ContraceptiveMethod.MonthlyInjection
        val given = today.minusDays(33)
        assertEquals(
            mapOf(
                given to ContraceptionMark.Done,
                today.minusDays(3) to overdue(method, ContraceptiveEvent.Injection),
                today.plusDays(27) to due(method, ContraceptiveEvent.Injection),
            ),
            marks(ContraceptionSettings(method, given), given),
        )
    }

    @Test
    fun `an injection logged late or on its own day is no longer overdue`() {
        val method = ContraceptiveMethod.MonthlyInjection
        val settings = ContraceptionSettings(method, today.minusDays(33))
        listOf(today, today.minusDays(3)).forEach { given ->
            assertEquals(
                mapOf(given to ContraceptionMark.Done, given.plusDays(30) to due(method, ContraceptiveEvent.Injection)),
                marks(settings, given),
            )
        }
    }

    @Test
    fun `only the latest missed custom date is overdue`() {
        val method = ContraceptiveMethod.Custom
        assertEquals(
            mapOf(
                today.minusDays(5) to overdue(method, ContraceptiveEvent.Custom),
                today.plusDays(5) to due(method, ContraceptiveEvent.Custom),
            ),
            marks(ContraceptionSettings(method, today.minusDays(25), customIntervalDays = 10)),
        )
    }

    @Test
    fun `a missed replacement stays overdue until it is logged from its notice on`() {
        val method = ContraceptiveMethod.Implant
        val replaceOn = today.minusDays(40)
        val settings = ContraceptionSettings(method, replaceOn.minusYears(3), durationYears = 3)
        val late = mapOf(replaceOn to overdue(method, ContraceptiveEvent.Replacement))
        assertEquals(late, marks(settings))
        val old = replaceOn.minusYears(1)
        assertEquals(late + (old to ContraceptionMark.Done), marks(settings, old))
        listOf(replaceOn.minusDays(7), today).forEach { assertEquals(mapOf(it to ContraceptionMark.Done), marks(settings, it)) }
    }
}
