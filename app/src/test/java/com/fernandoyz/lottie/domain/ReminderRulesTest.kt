package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.MenstruationRecord
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** REMINDERS §1. Synthetic dates only; never real user data. */
class ReminderRulesTest {

    // 01/06 - 04/06 with a 28 day cycle: next start 29/06, fertile window 10/06 - 15/06.
    private val record = MenstruationRecord(1, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 4))
    private val all = Reminder.entries.toSet()
    private val periodSoon = setOf(Reminder.PeriodSoon)

    // A method with an event every day that keeps the ovulation estimates, so the other reminders are unaffected.
    private val everyDay = ContraceptionSettings(ContraceptiveMethod.Custom, LocalDate.of(2026, 1, 1), customIntervalDays = 1)

    private fun due(
        today: LocalDate,
        records: List<MenstruationRecord> = listOf(record),
        loggedToday: Boolean = true,
        enabled: Set<Reminder> = all,
        contraception: ContraceptionSettings = everyDay,
        contraceptionDoneToday: Boolean = false,
        lastContraceptionLogged: LocalDate? = null,
    ) = ReminderRules.due(
        enabled, records, manualCycleLengthDays = null, loggedToday = loggedToday, today = today,
        contraception = contraception,
        contraceptionDoneToday = contraceptionDoneToday,
        lastContraceptionLogged = lastContraceptionLogged,
    )

    private val pill = setOf(Reminder.Pill)

    @Test
    fun `contraception reminder is due only on the method's scheduled days`() {
        // Patch from 01/06: new on 01/06, changes on 08/06 and 15/06, removed on 22/06, nothing in between.
        val patch = ContraceptionSettings(ContraceptiveMethod.Patch, LocalDate.of(2026, 6, 1))
        listOf(1, 8, 15, 22, 29).forEach { day ->
            assertEquals("day $day", pill, due(LocalDate.of(2026, 6, day), enabled = pill, contraception = patch))
        }
        listOf(2, 7, 9, 23, 28).forEach { day ->
            assertEquals("day $day", emptySet<Reminder>(), due(LocalDate.of(2026, 6, day), enabled = pill, contraception = patch))
        }
    }

    @Test
    fun `contraception reminder is not due when today's log already says it was done`() {
        val minipill = ContraceptionSettings(ContraceptiveMethod.ProgestinPill, LocalDate.of(2026, 6, 1))
        val day = LocalDate.of(2026, 6, 10)

        assertEquals(pill, due(day, enabled = pill, contraception = minipill))
        assertEquals(emptySet<Reminder>(), due(day, enabled = pill, contraception = minipill, contraceptionDoneToday = true))
    }

    @Test
    fun `contraception reminder counts an injection from the last logged one`() {
        // Monthly injection set on 01/06 but given on 05/06: due 05/07 (with notice on 03/07), not 01/07.
        val monthly = ContraceptionSettings(ContraceptiveMethod.MonthlyInjection, LocalDate.of(2026, 6, 1))
        val logged = LocalDate.of(2026, 6, 5)

        assertEquals(emptySet<Reminder>(), due(LocalDate.of(2026, 7, 1), enabled = pill, contraception = monthly, lastContraceptionLogged = logged))
        assertEquals(pill, due(LocalDate.of(2026, 7, 3), enabled = pill, contraception = monthly, lastContraceptionLogged = logged))
        assertEquals(pill, due(LocalDate.of(2026, 7, 5), enabled = pill, contraception = monthly, lastContraceptionLogged = logged))
    }

    @Test
    fun `contraception reminder is never due without a method`() {
        listOf(LocalDate.of(2026, 6, 2), LocalDate.of(2026, 6, 20), LocalDate.of(2026, 7, 15)).forEach { day ->
            assertEquals(emptySet<Reminder>(), due(day, enabled = pill, contraception = ContraceptionSettings()))
        }
    }

    @Test
    fun `contraception reminder says what the day's event is`() {
        val quarterly = ContraceptionSettings(ContraceptiveMethod.QuarterlyInjection, LocalDate.of(2026, 6, 1))
        val monthly = ContraceptionSettings(ContraceptiveMethod.MonthlyInjection, LocalDate.of(2026, 6, 1))

        // 84 days after 01/06 is 24/08; a week of notice on 17/08. Monthly: 31/08 - 2 = 29/06.
        assertEquals(
            ContraceptionReminder(ContraceptiveEvent.InjectionSoon, days = 7),
            ReminderRules.contraceptionReminder(quarterly, LocalDate.of(2026, 8, 17), lastLogged = null, doneToday = false),
        )
        assertEquals(
            ContraceptionReminder(ContraceptiveEvent.InjectionSoon, days = 2),
            ReminderRules.contraceptionReminder(monthly, LocalDate.of(2026, 6, 29), lastLogged = null, doneToday = false),
        )
        assertEquals(
            ContraceptionReminder(ContraceptiveEvent.Injection),
            ReminderRules.contraceptionReminder(monthly, LocalDate.of(2026, 7, 1), lastLogged = null, doneToday = false),
        )
        assertEquals(null, ReminderRules.contraceptionReminder(monthly, LocalDate.of(2026, 7, 1), lastLogged = null, doneToday = true))
        assertEquals(null, ReminderRules.contraceptionReminder(ContraceptionSettings(), LocalDate.of(2026, 7, 1), lastLogged = null, doneToday = false))
    }

    @Test
    fun `fertile window reminder is not due with a method that suppresses ovulation`() {
        val fertile = setOf(Reminder.FertileWindow)
        val ring = ContraceptionSettings(ContraceptiveMethod.Ring, LocalDate.of(2026, 6, 1))
        val iud = ContraceptionSettings(ContraceptiveMethod.Iud, LocalDate.of(2026, 6, 1), durationYears = 5)

        assertEquals(emptySet<Reminder>(), due(LocalDate.of(2026, 6, 10), enabled = fertile, contraception = ring))
        // The IUD keeps the estimates (contraception S4).
        assertEquals(fertile, due(LocalDate.of(2026, 6, 10), enabled = fertile, contraception = iud))
        // Menstruation reminders stay.
        assertEquals(periodSoon, due(LocalDate.of(2026, 6, 27), enabled = periodSoon, contraception = ring))
    }

    @Test
    fun `period reminder is due two days before the estimated start`() {
        assertEquals(setOf(Reminder.PeriodSoon), due(LocalDate.of(2026, 6, 27), enabled = periodSoon))
        assertEquals(emptySet<Reminder>(), due(LocalDate.of(2026, 6, 26), enabled = periodSoon))
        assertEquals(emptySet<Reminder>(), due(LocalDate.of(2026, 6, 28), enabled = periodSoon))
    }

    @Test
    fun `period reminder is not due during a menstruation in progress`() {
        // A long ongoing menstruation reaching two days before the estimated start.
        val ongoing = MenstruationRecord(1, LocalDate.of(2026, 6, 1), null)

        assertEquals(emptySet<Reminder>(), due(LocalDate.of(2026, 6, 27), records = listOf(ongoing), enabled = periodSoon))
    }

    @Test
    fun `fertile window reminder is due only on its first day`() {
        val fertile = setOf(Reminder.FertileWindow)
        assertEquals(fertile, due(LocalDate.of(2026, 6, 10), enabled = fertile))
        assertEquals(emptySet<Reminder>(), due(LocalDate.of(2026, 6, 9), enabled = fertile))
        assertEquals(emptySet<Reminder>(), due(LocalDate.of(2026, 6, 11), enabled = fertile))
    }

    @Test
    fun `daily log reminder is due only when today has no log`() {
        val dailyLog = setOf(Reminder.DailyLog)
        assertEquals(dailyLog, due(LocalDate.of(2026, 6, 20), loggedToday = false, enabled = dailyLog))
        assertEquals(emptySet<Reminder>(), due(LocalDate.of(2026, 6, 20), loggedToday = true, enabled = dailyLog))
    }

    @Test
    fun `without records only the daily log and pill reminders can be due`() {
        assertEquals(
            setOf(Reminder.DailyLog, Reminder.Pill),
            due(LocalDate.of(2026, 6, 20), records = emptyList(), loggedToday = false),
        )
    }

    @Test
    fun `period start reminder is due on the estimated start day`() {
        assertEquals(setOf(Reminder.PeriodStart, Reminder.Pill), due(LocalDate.of(2026, 6, 29)))
        assertEquals(setOf(Reminder.Pill), due(LocalDate.of(2026, 6, 28)))
        assertEquals(setOf(Reminder.Pill), due(LocalDate.of(2026, 6, 30)))
    }

    @Test
    fun `period start reminder is not due during a menstruation in progress`() {
        // A long ongoing menstruation reaching the estimated start.
        val ongoing = MenstruationRecord(1, LocalDate.of(2026, 6, 1), null)

        assertEquals(setOf(Reminder.Pill), due(LocalDate.of(2026, 6, 29), records = listOf(ongoing)))
    }

    @Test
    fun `period end reminder is due on the last marked day`() {
        val ongoing = MenstruationRecord(1, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 4))

        assertEquals(setOf(Reminder.PeriodEnd, Reminder.Pill), due(LocalDate.of(2026, 6, 4), records = listOf(ongoing)))
        assertEquals(setOf(Reminder.Pill), due(LocalDate.of(2026, 6, 3), records = listOf(ongoing)))
        assertEquals(setOf(Reminder.Pill), due(LocalDate.of(2026, 6, 5), records = listOf(ongoing)))
    }

    @Test
    fun `period end reminder is not due for a menstruation without a marked end`() {
        val noEnd = MenstruationRecord(1, LocalDate.of(2026, 6, 1), null)

        assertEquals(setOf(Reminder.Pill), due(LocalDate.of(2026, 6, 4), records = listOf(noEnd)))
    }

    @Test
    fun `pill reminder is due every day`() {
        listOf(LocalDate.of(2026, 6, 2), LocalDate.of(2026, 6, 20), LocalDate.of(2026, 7, 15)).forEach { day ->
            assertEquals(setOf(Reminder.Pill), due(day, enabled = setOf(Reminder.Pill)))
        }
    }

    @Test
    fun `disabled reminders are never due`() {
        assertEquals(
            emptySet<Reminder>(),
            due(LocalDate.of(2026, 6, 10), loggedToday = false, enabled = setOf(Reminder.PeriodSoon)),
        )
    }

    @Test
    fun `next run is today at the chosen time when it has not passed`() {
        assertEquals(
            LocalDateTime.of(2026, 6, 10, 9, 0),
            ReminderRules.nextRun(LocalDateTime.of(2026, 6, 10, 7, 30), LocalTime.of(9, 0)),
        )
    }

    @Test
    fun `a time a few minutes ahead still runs today`() {
        assertEquals(
            LocalDateTime.of(2026, 6, 10, 9, 0),
            ReminderRules.nextRun(LocalDateTime.of(2026, 6, 10, 8, 50), LocalTime.of(9, 0)),
        )
    }

    @Test
    fun `next run is tomorrow when the time has passed or is about to`() {
        val nine = LocalTime.of(9, 0)
        assertEquals(LocalDateTime.of(2026, 6, 11, 9, 0), ReminderRules.nextRun(LocalDateTime.of(2026, 6, 10, 9, 5), nine))
        // A worker that wakes a few seconds early must not schedule itself again for the same day.
        assertEquals(
            LocalDateTime.of(2026, 6, 11, 9, 0),
            ReminderRules.nextRun(LocalDateTime.of(2026, 6, 10, 8, 59, 50), nine, afterARun = true),
        )
    }

    // Saved at 16:29:41 for 16:30 it was scheduled for the next day (bug reported 2026-11-29).
    @Test
    fun `a time saved less than a minute ahead still runs today`() {
        assertEquals(
            LocalDateTime.of(2026, 11, 29, 16, 30),
            ReminderRules.nextRun(LocalDateTime.of(2026, 11, 29, 16, 29, 41), LocalTime.of(16, 30)),
        )
        assertEquals(
            LocalDateTime.of(2026, 11, 30, 16, 30),
            ReminderRules.nextRun(LocalDateTime.of(2026, 11, 29, 16, 30), LocalTime.of(16, 30)),
        )
    }
}
