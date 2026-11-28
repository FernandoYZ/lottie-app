package com.fernandoyz.lottie.data.reminders

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.fernandoyz.lottie.domain.Reminder
import com.fernandoyz.lottie.domain.ReminderSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.LocalTime

/**
 * Reminder settings in the same Preferences DataStore as the setup (REMINDERS §2 and §6).
 *
 * Keys (keep stable, they are the persisted format):
 * - `reminders_enabled` (Set<String>): [Reminder] names that are on.
 * - `reminder_time_minutes_<Name>` (Int): minutes after midnight of that reminder's check.
 * - `reminder_text_<Name>` (String): custom text; missing means the original text.
 * - `reminder_last_run_epoch_day_<Name>` (Long): last day that reminder's check ran.
 * - `reminders_time_minutes` (Int) and `reminders_last_run_epoch_day` (Long): the single time and
 *   last run of the previous version. Never written again; read as the fallback of the
 *   per-reminder keys so nothing configured before is lost (REMINDERS §6.4).
 *
 * Read and write failures are propagated to the caller.
 */
class ReminderRepository(private val dataStore: DataStore<Preferences>) {

    val settings: Flow<ReminderSettings> = dataStore.data.map { preferences ->
        val singleTime = preferences[LEGACY_TIME_MINUTES]?.let(::minutesToTime) ?: ReminderSettings.DEFAULT_TIME
        ReminderSettings(
            enabled = preferences[ENABLED].orEmpty().mapNotNull { name -> Reminder.entries.firstOrNull { it.name == name } }.toSet(),
            times = Reminder.entries.associateWith { reminder ->
                preferences[timeKey(reminder)]?.let(::minutesToTime) ?: singleTime
            },
            texts = Reminder.entries.mapNotNull { reminder -> preferences[textKey(reminder)]?.let { reminder to it } }.toMap(),
        )
    }

    suspend fun setEnabled(reminder: Reminder, enabled: Boolean) {
        dataStore.edit {
            val current = it[ENABLED].orEmpty()
            it[ENABLED] = if (enabled) current + reminder.name else current - reminder.name
        }
    }

    suspend fun setTime(reminder: Reminder, time: LocalTime) {
        dataStore.edit { it[timeKey(reminder)] = time.hour * 60 + time.minute }
    }

    /** Stores at most 100 characters; a blank text goes back to the original one (REMINDERS §6.1). */
    suspend fun setText(reminder: Reminder, text: String) {
        val clean = ReminderSettings.cleanText(text)
        dataStore.edit { if (clean == null) it.remove(textKey(reminder)) else it[textKey(reminder)] = clean }
    }

    /** Marks [day] as run for [reminder]; false when it had already run that day. */
    suspend fun markRun(reminder: Reminder, day: LocalDate): Boolean {
        var firstRun = false
        dataStore.edit {
            val lastRun = it[lastRunKey(reminder)] ?: it[LEGACY_LAST_RUN_EPOCH_DAY]?.takeIf { reminder in LEGACY_REMINDERS }
            firstRun = lastRun != day.toEpochDay()
            it[lastRunKey(reminder)] = day.toEpochDay()
        }
        return firstRun
    }

    private companion object {
        val ENABLED = stringSetPreferencesKey("reminders_enabled")
        val LEGACY_TIME_MINUTES = intPreferencesKey("reminders_time_minutes")
        val LEGACY_LAST_RUN_EPOCH_DAY = longPreferencesKey("reminders_last_run_epoch_day")

        /** The reminders the single daily check of the previous version covered. */
        val LEGACY_REMINDERS = setOf(Reminder.PeriodSoon, Reminder.FertileWindow, Reminder.DailyLog)

        fun timeKey(reminder: Reminder) = intPreferencesKey("reminder_time_minutes_${reminder.name}")
        fun textKey(reminder: Reminder) = stringPreferencesKey("reminder_text_${reminder.name}")
        fun lastRunKey(reminder: Reminder) = longPreferencesKey("reminder_last_run_epoch_day_${reminder.name}")

        fun minutesToTime(minutes: Int): LocalTime = LocalTime.of(minutes / 60, minutes % 60)
    }
}
