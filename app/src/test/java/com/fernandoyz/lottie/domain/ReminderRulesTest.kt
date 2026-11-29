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

    private fun due(
        today: LocalDate,
        records: List<MenstruationRecord> = listOf(record),
        loggedToday: Boolean = true,
        enabled: Set<Reminder> = all,
    ) = ReminderRules.due(enabled, records, manualCycleLengthDays = null, loggedToday = loggedToday, today = today)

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
