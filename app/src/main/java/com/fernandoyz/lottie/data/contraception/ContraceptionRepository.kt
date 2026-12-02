package com.fernandoyz.lottie.data.contraception

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.fernandoyz.lottie.domain.ContraceptionSettings
import com.fernandoyz.lottie.domain.ContraceptiveMethod
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/**
 * contraception S1, S5: the contraceptive method in the same Preferences DataStore as the other settings, so the
 * encrypted backup (which copies every preference) includes it.
 *
 * Keys (keep stable, they are the persisted format):
 * - `contraception_method` (String): [ContraceptiveMethod] name; missing means None.
 * - `contraception_start_epoch_day` (Long), `contraception_pill_active_days` (Int), `contraception_pill_break_days` (Int),
 *   `contraception_duration_years` (Int), `contraception_custom_interval_days` (Int).
 *
 * Read and write failures are propagated to the caller.
 */
class ContraceptionRepository(private val dataStore: DataStore<Preferences>) {

    val settings: Flow<ContraceptionSettings> = dataStore.data.map { preferences ->
        val defaults = ContraceptionSettings()
        ContraceptionSettings(
            method = preferences[METHOD]?.let { name -> ContraceptiveMethod.entries.firstOrNull { it.name == name } } ?: ContraceptiveMethod.None,
            startDate = preferences[START]?.let(LocalDate::ofEpochDay),
            pillActiveDays = preferences[PILL_ACTIVE] ?: defaults.pillActiveDays,
            pillBreakDays = preferences[PILL_BREAK] ?: defaults.pillBreakDays,
            durationYears = preferences[DURATION_YEARS],
            customIntervalDays = preferences[CUSTOM_INTERVAL],
        )
    }.distinctUntilChanged()

    /** Saves the whole setting; null fields are removed. */
    suspend fun save(settings: ContraceptionSettings) {
        dataStore.edit {
            it[METHOD] = settings.method.name
            settings.startDate?.let { date -> it[START] = date.toEpochDay() } ?: it.remove(START)
            it[PILL_ACTIVE] = settings.pillActiveDays
            it[PILL_BREAK] = settings.pillBreakDays
            settings.durationYears?.let { years -> it[DURATION_YEARS] = years } ?: it.remove(DURATION_YEARS)
            settings.customIntervalDays?.let { days -> it[CUSTOM_INTERVAL] = days } ?: it.remove(CUSTOM_INTERVAL)
        }
    }

    private companion object {
        val METHOD = stringPreferencesKey("contraception_method")
        val START = longPreferencesKey("contraception_start_epoch_day")
        val PILL_ACTIVE = intPreferencesKey("contraception_pill_active_days")
        val PILL_BREAK = intPreferencesKey("contraception_pill_break_days")
        val DURATION_YEARS = intPreferencesKey("contraception_duration_years")
        val CUSTOM_INTERVAL = intPreferencesKey("contraception_custom_interval_days")
    }
}
