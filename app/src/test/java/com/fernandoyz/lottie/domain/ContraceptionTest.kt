package com.fernandoyz.lottie.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** contraception S1, S2, S4: what each method asks for on a day. Synthetic dates only. */
class ContraceptionTest {

    private fun day(month: Int, dayOfMonth: Int) = LocalDate.of(2026, month, dayOfMonth)
    private val start = day(6, 1)

    private fun event(settings: ContraceptionSettings, date: LocalDate, lastLogged: LocalDate? = null) =
        Contraception.eventOn(settings, date, lastLogged)

    @Test
    fun `no method asks for nothing`() {
        assertNull(event(ContraceptionSettings(), day(6, 5)))
    }

    @Test
    fun `a 21+7 combined pill is taken 21 days and the new pack starts after the break`() {
        val pill = ContraceptionSettings(ContraceptiveMethod.CombinedPill, start, pillActiveDays = 21, pillBreakDays = 7)

        assertEquals(ContraceptiveEvent.TakePill, event(pill, day(6, 1)))
        assertEquals(ContraceptiveEvent.TakePill, event(pill, day(6, 21)))
        assertNull(event(pill, day(6, 22)))
        assertNull(event(pill, day(6, 28)))
        assertEquals(ContraceptiveEvent.StartNewPack, event(pill, day(6, 29)))
        assertEquals(ContraceptiveEvent.TakePill, event(pill, day(6, 30)))
    }

    @Test
    fun `a continuous pill and the minipill are taken every day`() {
        val continuous = ContraceptionSettings(ContraceptiveMethod.CombinedPill, start, pillActiveDays = 28, pillBreakDays = 0)
        val minipill = ContraceptionSettings(ContraceptiveMethod.ProgestinPill, start)

        assertEquals(ContraceptiveEvent.TakePill, event(continuous, day(6, 29)))
        assertEquals(ContraceptiveEvent.TakePill, event(minipill, day(7, 15)))
    }

    @Test
    fun `the minipill without a start day is taken every day`() {
        assertEquals(ContraceptiveEvent.TakePill, event(ContraceptionSettings(ContraceptiveMethod.ProgestinPill), day(7, 15)))
    }

    @Test
    fun `nothing is asked before the start day`() {
        assertNull(event(ContraceptionSettings(ContraceptiveMethod.ProgestinPill, start), day(5, 31)))
    }

    @Test
    fun `a patch is changed weekly for three weeks and the fourth is free`() {
        val patch = ContraceptionSettings(ContraceptiveMethod.Patch, start)

        assertEquals(ContraceptiveEvent.ChangePatch, event(patch, day(6, 8)))
        assertEquals(ContraceptiveEvent.ChangePatch, event(patch, day(6, 15)))
        assertEquals(ContraceptiveEvent.RemovePatch, event(patch, day(6, 22)))
        assertNull(event(patch, day(6, 25)))
        assertEquals(ContraceptiveEvent.NewPatch, event(patch, day(6, 29)))
        assertNull(event(patch, day(6, 9)))
    }

    @Test
    fun `a ring stays three weeks and a new one goes in a week later`() {
        val ring = ContraceptionSettings(ContraceptiveMethod.Ring, start)

        assertEquals(ContraceptiveEvent.RemoveRing, event(ring, day(6, 22)))
        assertEquals(ContraceptiveEvent.InsertRing, event(ring, day(6, 29)))
        assertNull(event(ring, day(6, 10)))
    }

    @Test
    fun `a monthly injection warns 2 days before and is due every 30 days`() {
        val injection = ContraceptionSettings(ContraceptiveMethod.MonthlyInjection, start)

        assertEquals(ContraceptiveEvent.InjectionSoon, event(injection, day(6, 29)))
        assertEquals(ContraceptiveEvent.Injection, event(injection, day(7, 1)))
        assertNull(event(injection, day(6, 30)))
    }

    @Test
    fun `a logged injection on another day moves the next one`() {
        val injection = ContraceptionSettings(ContraceptiveMethod.MonthlyInjection, start)

        // Given on 03/07 instead of 01/07: the next one is 02/08, not 31/07 (which is now its 2-day notice).
        assertEquals(ContraceptiveEvent.InjectionSoon, event(injection, day(7, 31), lastLogged = day(7, 3)))
        assertEquals(ContraceptiveEvent.Injection, event(injection, day(8, 2), lastLogged = day(7, 3)))
    }

    @Test
    fun `a quarterly injection warns a week before and is due every 12 weeks`() {
        val injection = ContraceptionSettings(ContraceptiveMethod.QuarterlyInjection, start)

        assertEquals(ContraceptiveEvent.InjectionSoon, event(injection, day(8, 17)))
        assertEquals(ContraceptiveEvent.Injection, event(injection, day(8, 24)))
    }

    @Test
    fun `an implant warns a month before its replacement`() {
        val implant = ContraceptionSettings(ContraceptiveMethod.Implant, start, durationYears = 3)

        assertEquals(ContraceptiveEvent.ReplacementSoon, event(implant, LocalDate.of(2029, 5, 1)))
        assertEquals(ContraceptiveEvent.Replacement, event(implant, LocalDate.of(2029, 6, 1)))
        assertNull(event(implant, LocalDate.of(2027, 6, 1)))
    }

    @Test
    fun `a custom interval repeats from the latest logged day`() {
        val custom = ContraceptionSettings(ContraceptiveMethod.Custom, start, customIntervalDays = 10)

        assertEquals(ContraceptiveEvent.Custom, event(custom, day(6, 11)))
        assertEquals(ContraceptiveEvent.Custom, event(custom, day(6, 21)))
        assertEquals(ContraceptiveEvent.Custom, event(custom, day(6, 23), lastLogged = day(6, 13)))
    }

    @Test
    fun `only methods that suppress ovulation hide the ovulation estimates`() {
        val hiding = ContraceptiveMethod.entries.filter { it.suppressesOvulation }.toSet()

        assertEquals(
            setOf(
                ContraceptiveMethod.CombinedPill, ContraceptiveMethod.ProgestinPill, ContraceptiveMethod.Patch,
                ContraceptiveMethod.Ring, ContraceptiveMethod.MonthlyInjection, ContraceptiveMethod.QuarterlyInjection,
                ContraceptiveMethod.Implant,
            ),
            hiding,
        )
        assertFalse(ContraceptiveMethod.Iud.suppressesOvulation)
        assertTrue(ContraceptiveMethod.CombinedPill.suppressesOvulation)
    }

    @Test
    fun `a method without its start day asks for nothing`() {
        assertNull(event(ContraceptionSettings(ContraceptiveMethod.MonthlyInjection, startDate = null), day(7, 1)))
    }
}
