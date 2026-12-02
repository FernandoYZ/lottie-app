package com.fernandoyz.lottie.data.reminders

import com.fernandoyz.lottie.data.InMemoryDataStore
import com.fernandoyz.lottie.data.dailylog.DailyLogRepository
import com.fernandoyz.lottie.data.dailylog.FakeDailyLogDao
import com.fernandoyz.lottie.data.history.FakeMenstruationRecordDao
import com.fernandoyz.lottie.data.history.HistoryRepository
import com.fernandoyz.lottie.data.repository.SetupRepository
import com.fernandoyz.lottie.data.contraception.ContraceptionRepository
import com.fernandoyz.lottie.domain.ContraceptionReminder
import com.fernandoyz.lottie.domain.ContraceptionSettings
import com.fernandoyz.lottie.domain.ContraceptiveEvent
import com.fernandoyz.lottie.domain.ContraceptiveMethod
import com.fernandoyz.lottie.domain.Reminder
import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.model.Mood
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Ignore
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset

/** REMINDERS §1 and §6 through the stored data. Synthetic dates only; never real user data. */
class ReminderCheckTest {

    private val dataStore = InMemoryDataStore()
    private val setup = SetupRepository(dataStore)
    private val reminders = ReminderRepository(dataStore)
    private val history = HistoryRepository(FakeMenstruationRecordDao(), setup)
    private val dailyLogs = DailyLogRepository(FakeDailyLogDao())
    private val contraception = ContraceptionRepository(dataStore)
    private val all = Reminder.entries.toSet()
    private val minipill = ContraceptionSettings(ContraceptiveMethod.ProgestinPill, LocalDate.of(2026, 1, 1))

    private fun check(today: LocalDate) = ReminderCheck(
        reminders, history, setup, dailyLogs, contraception,
        Clock.fixed(today.atTime(9, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC),
    )

    @Test
    fun `sends the enabled reminders due today with the stored data`() = runTest {
        // 01/06 - 04/06 with a manual 26 day cycle: next start 27/06, two days of notice on 25/06.
        val today = LocalDate.of(2026, 6, 25)
        history.add(LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 4), today)
        setup.setManualCycleLength(26)
        contraception.save(minipill)
        Reminder.entries.forEach { reminders.setEnabled(it, true) }

        assertEquals(setOf(Reminder.PeriodSoon, Reminder.DailyLog, Reminder.Pill), check(today).run(all).reminders)
    }

    @Test
    fun `sends the period start and end reminders with the stored data`() = runTest {
        reminders.setEnabled(Reminder.PeriodStart, true)
        reminders.setEnabled(Reminder.PeriodEnd, true)
        // 01/06 - 04/06 with a manual 26 day cycle: next start 27/06.
        history.add(LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 4), LocalDate.of(2026, 6, 4))
        setup.setManualCycleLength(26)

        assertEquals(setOf(Reminder.PeriodEnd), check(LocalDate.of(2026, 6, 4)).run(all).reminders)
        assertEquals(setOf(Reminder.PeriodStart), check(LocalDate.of(2026, 6, 27)).run(all).reminders)
    }

    @Test
    fun `a day with a log does not get the daily log reminder`() = runTest {
        val today = LocalDate.of(2026, 6, 20)
        reminders.setEnabled(Reminder.DailyLog, true)
        dailyLogs.save(DailyLog(today, moods = setOf(Mood.Calm)))

        assertEquals(emptySet<Reminder>(), check(today).run(setOf(Reminder.DailyLog)).reminders)
    }

    @Test
    fun `runs only once per day`() = runTest {
        val today = LocalDate.of(2026, 6, 20)
        reminders.setEnabled(Reminder.DailyLog, true)

        assertEquals(setOf(Reminder.DailyLog), check(today).run(setOf(Reminder.DailyLog)).reminders)
        assertEquals(emptySet<Reminder>(), check(today).run(setOf(Reminder.DailyLog)).reminders)
        assertEquals(setOf(Reminder.DailyLog), check(today.plusDays(1)).run(setOf(Reminder.DailyLog)).reminders)
    }

    @Test
    fun `each reminder runs once per day on its own`() = runTest {
        val today = LocalDate.of(2026, 6, 20)
        reminders.setEnabled(Reminder.DailyLog, true)
        reminders.setEnabled(Reminder.Pill, true)
        contraception.save(minipill)

        assertEquals(setOf(Reminder.Pill), check(today).run(setOf(Reminder.Pill)).reminders)
        assertEquals(setOf(Reminder.DailyLog), check(today).run(setOf(Reminder.DailyLog)).reminders)
        assertEquals(emptySet<Reminder>(), check(today).run(setOf(Reminder.Pill, Reminder.DailyLog)).reminders)
    }

    @Test
    fun `a reminder that is off is not checked`() = runTest {
        val today = LocalDate.of(2026, 6, 20)
        reminders.setEnabled(Reminder.DailyLog, true)

        assertEquals(emptySet<Reminder>(), check(today).run(setOf(Reminder.Pill)).reminders)
        assertEquals(setOf(Reminder.DailyLog), check(today).run(setOf(Reminder.DailyLog)).reminders)
    }

    @Test
    fun `contraception reminder follows the stored method`() = runTest {
        val pill = setOf(Reminder.Pill)
        reminders.setEnabled(Reminder.Pill, true)
        // Without a method it never fires.
        assertEquals(DueReminders(emptySet(), null), check(LocalDate.of(2026, 6, 1)).run(pill))

        // Monthly injection from 01/06: notice on 29/06, due on 01/07.
        contraception.save(ContraceptionSettings(ContraceptiveMethod.MonthlyInjection, LocalDate.of(2026, 6, 1)))
        assertEquals(
            DueReminders(pill, ContraceptionReminder(ContraceptiveEvent.InjectionSoon, days = 2)),
            check(LocalDate.of(2026, 6, 29)).run(pill),
        )
        assertEquals(DueReminders(pill, ContraceptionReminder(ContraceptiveEvent.Injection)), check(LocalDate.of(2026, 7, 1)).run(pill))
    }

    // Needs DailyLog.contraception to be stored (contraception T3, Room v6): remove @Ignore after merging T3.
    @Ignore("Until contraception T3 stores DailyLog.contraception")
    @Test
    fun `contraception reminder counts from the last logged day`() = runTest {
        val pill = setOf(Reminder.Pill)
        reminders.setEnabled(Reminder.Pill, true)
        // Monthly injection set on 01/06, logged as given on 05/06: the next one counts from 05/06 (05/07).
        contraception.save(ContraceptionSettings(ContraceptiveMethod.MonthlyInjection, LocalDate.of(2026, 6, 1)))
        dailyLogs.save(DailyLog(LocalDate.of(2026, 6, 5), contraception = true))
        assertEquals(DueReminders(emptySet(), null), check(LocalDate.of(2026, 7, 1)).run(pill))
        assertEquals(
            DueReminders(pill, ContraceptionReminder(ContraceptiveEvent.InjectionSoon, days = 2)),
            check(LocalDate.of(2026, 7, 3)).run(pill),
        )
        assertEquals(DueReminders(pill, ContraceptionReminder(ContraceptiveEvent.Injection)), check(LocalDate.of(2026, 7, 5)).run(pill))
    }

    // Needs DailyLog.contraception to be stored (contraception T3, Room v6): remove @Ignore after merging T3.
    @Ignore("Until contraception T3 stores DailyLog.contraception")
    @Test
    fun `contraception reminder is not sent when today's log says it was done`() = runTest {
        val today = LocalDate.of(2026, 6, 20)
        reminders.setEnabled(Reminder.Pill, true)
        contraception.save(minipill)
        dailyLogs.save(DailyLog(today, contraception = true))

        assertEquals(DueReminders(emptySet(), null), check(today).run(setOf(Reminder.Pill)))
    }

    @Test
    fun `with every reminder off nothing is sent`() = runTest {
        assertEquals(emptySet<Reminder>(), check(LocalDate.of(2026, 6, 20)).run(all).reminders)
    }
}
