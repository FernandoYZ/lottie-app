package com.fernandoyz.lottie.data.reminders

import com.fernandoyz.lottie.data.InMemoryDataStore
import com.fernandoyz.lottie.data.dailylog.DailyLogRepository
import com.fernandoyz.lottie.data.dailylog.FakeDailyLogDao
import com.fernandoyz.lottie.data.history.FakeMenstruationRecordDao
import com.fernandoyz.lottie.data.history.HistoryRepository
import com.fernandoyz.lottie.data.repository.SetupRepository
import com.fernandoyz.lottie.domain.Reminder
import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.model.Mood
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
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
    private val all = Reminder.entries.toSet()

    private fun check(today: LocalDate) = ReminderCheck(
        reminders, history, setup, dailyLogs,
        Clock.fixed(today.atTime(9, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC),
    )

    @Test
    fun `sends the enabled reminders due today with the stored data`() = runTest {
        // 01/06 - 04/06 with a manual 26 day cycle: next start 27/06, two days of notice on 25/06.
        val today = LocalDate.of(2026, 6, 25)
        history.add(LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 4), today)
        setup.setManualCycleLength(26)
        Reminder.entries.forEach { reminders.setEnabled(it, true) }

        assertEquals(setOf(Reminder.PeriodSoon, Reminder.DailyLog, Reminder.Pill), check(today).run(all))
    }

    @Test
    fun `sends the period start and end reminders with the stored data`() = runTest {
        reminders.setEnabled(Reminder.PeriodStart, true)
        reminders.setEnabled(Reminder.PeriodEnd, true)
        // 01/06 - 04/06 with a manual 26 day cycle: next start 27/06.
        history.add(LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 4), LocalDate.of(2026, 6, 4))
        setup.setManualCycleLength(26)

        assertEquals(setOf(Reminder.PeriodEnd), check(LocalDate.of(2026, 6, 4)).run(all))
        assertEquals(setOf(Reminder.PeriodStart), check(LocalDate.of(2026, 6, 27)).run(all))
    }

    @Test
    fun `a day with a log does not get the daily log reminder`() = runTest {
        val today = LocalDate.of(2026, 6, 20)
        reminders.setEnabled(Reminder.DailyLog, true)
        dailyLogs.save(DailyLog(today, moods = setOf(Mood.Calm)))

        assertEquals(emptySet<Reminder>(), check(today).run(setOf(Reminder.DailyLog)))
    }

    @Test
    fun `runs only once per day`() = runTest {
        val today = LocalDate.of(2026, 6, 20)
        reminders.setEnabled(Reminder.DailyLog, true)

        assertEquals(setOf(Reminder.DailyLog), check(today).run(setOf(Reminder.DailyLog)))
        assertEquals(emptySet<Reminder>(), check(today).run(setOf(Reminder.DailyLog)))
        assertEquals(setOf(Reminder.DailyLog), check(today.plusDays(1)).run(setOf(Reminder.DailyLog)))
    }

    @Test
    fun `each reminder runs once per day on its own`() = runTest {
        val today = LocalDate.of(2026, 6, 20)
        reminders.setEnabled(Reminder.DailyLog, true)
        reminders.setEnabled(Reminder.Pill, true)

        assertEquals(setOf(Reminder.Pill), check(today).run(setOf(Reminder.Pill)))
        assertEquals(setOf(Reminder.DailyLog), check(today).run(setOf(Reminder.DailyLog)))
        assertEquals(emptySet<Reminder>(), check(today).run(setOf(Reminder.Pill, Reminder.DailyLog)))
    }

    @Test
    fun `a reminder that is off is not checked`() = runTest {
        val today = LocalDate.of(2026, 6, 20)
        reminders.setEnabled(Reminder.DailyLog, true)

        assertEquals(emptySet<Reminder>(), check(today).run(setOf(Reminder.Pill)))
        assertEquals(setOf(Reminder.DailyLog), check(today).run(setOf(Reminder.DailyLog)))
    }

    @Test
    fun `with every reminder off nothing is sent`() = runTest {
        assertEquals(emptySet<Reminder>(), check(LocalDate.of(2026, 6, 20)).run(all))
    }
}
