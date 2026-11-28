package com.fernandoyz.lottie.data.reminders

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.fernandoyz.lottie.data.InMemoryDataStore
import com.fernandoyz.lottie.domain.Reminder
import com.fernandoyz.lottie.domain.ReminderSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

/** REMINDERS §2 and §6. Synthetic values only. */
class ReminderRepositoryTest {

    private val dataStore = InMemoryDataStore()
    private val repository = ReminderRepository(dataStore)

    @Test
    fun `all reminders are off at 09_00 without custom text by default`() = runTest {
        val settings = repository.settings.first()

        assertEquals(ReminderSettings(), settings)
        assertEquals(emptySet<Reminder>(), settings.enabled)
        Reminder.entries.forEach {
            assertEquals(LocalTime.of(9, 0), settings.timeOf(it))
            assertNull(settings.textOf(it))
        }
    }

    @Test
    fun `switches are stored per reminder`() = runTest {
        repository.setEnabled(Reminder.DailyLog, true)
        repository.setEnabled(Reminder.Pill, true)
        repository.setEnabled(Reminder.PeriodSoon, true)
        repository.setEnabled(Reminder.PeriodSoon, false)

        assertEquals(setOf(Reminder.DailyLog, Reminder.Pill), repository.settings.first().enabled)
    }

    @Test
    fun `each reminder keeps its own time`() = runTest {
        repository.setTime(Reminder.Pill, LocalTime.of(21, 45))
        repository.setTime(Reminder.DailyLog, LocalTime.of(20, 30))

        val settings = repository.settings.first()
        assertEquals(LocalTime.of(21, 45), settings.timeOf(Reminder.Pill))
        assertEquals(LocalTime.of(20, 30), settings.timeOf(Reminder.DailyLog))
        assertEquals(LocalTime.of(9, 0), settings.timeOf(Reminder.PeriodStart))
    }

    @Test
    fun `the single time saved before is the starting time of every reminder and nothing is lost`() = runTest {
        // Settings as the previous version stored them (REMINDERS §6.4).
        dataStore.edit {
            it[stringSetPreferencesKey("reminders_enabled")] = setOf("PeriodSoon", "DailyLog")
            it[intPreferencesKey("reminders_time_minutes")] = 20 * 60 + 15
        }

        repository.setTime(Reminder.Pill, LocalTime.of(8, 0))

        val settings = repository.settings.first()
        assertEquals(setOf(Reminder.PeriodSoon, Reminder.DailyLog), settings.enabled)
        assertEquals(LocalTime.of(8, 0), settings.timeOf(Reminder.Pill))
        (Reminder.entries - Reminder.Pill).forEach { assertEquals(LocalTime.of(20, 15), settings.timeOf(it)) }
    }

    @Test
    fun `a custom text is stored and an empty one goes back to the original text`() = runTest {
        repository.setText(Reminder.Pill, "  Toma la pastilla azul  ")
        assertEquals("Toma la pastilla azul", repository.settings.first().textOf(Reminder.Pill))

        repository.setText(Reminder.Pill, "   ")
        assertNull(repository.settings.first().textOf(Reminder.Pill))
    }

    @Test
    fun `a custom text keeps at most 100 characters`() = runTest {
        repository.setText(Reminder.DailyLog, "a".repeat(150))

        assertEquals("a".repeat(100), repository.settings.first().textOf(Reminder.DailyLog))
    }

    @Test
    fun `a day is marked as run only once per reminder`() = runTest {
        val day = LocalDate.of(2026, 6, 10)

        assertTrue(repository.markRun(Reminder.Pill, day))
        assertFalse(repository.markRun(Reminder.Pill, day))
        assertTrue(repository.markRun(Reminder.DailyLog, day))
        assertTrue(repository.markRun(Reminder.Pill, day.plusDays(1)))
    }

    @Test
    fun `the day the single check already ran counts for the reminders it covered`() = runTest {
        val day = LocalDate.of(2026, 6, 10)
        dataStore.edit { it[longPreferencesKey("reminders_last_run_epoch_day")] = day.toEpochDay() }

        assertFalse(repository.markRun(Reminder.DailyLog, day))
        assertTrue(repository.markRun(Reminder.Pill, day))
        assertTrue(repository.markRun(Reminder.DailyLog, day.plusDays(1)))
    }
}
