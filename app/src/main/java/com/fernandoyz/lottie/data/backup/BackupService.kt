package com.fernandoyz.lottie.data.backup

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.fernandoyz.lottie.data.dailylog.DailyLogEntity
import com.fernandoyz.lottie.data.history.MenstruationRecordEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * "Exportar copia" and "Importar copia" (SECURITY §3). A copy carries both tables as stored, with their ids
 * (excluded cycles point to them), and every setting except the ones that belong to this phone:
 * "Bloquear Lottie", "Ocultar contenido sexual" and the reminders' last-run days.
 *
 * An import writes nothing until the file decrypts and reads completely. Then the database is replaced in
 * one transaction and the settings in one edit; if the second step fails the error reaches the caller and
 * importing the same file again finishes the job.
 */
class BackupService(
    private val readDatabase: suspend () -> Pair<List<MenstruationRecordEntity>, List<DailyLogEntity>>,
    private val replaceDatabase: suspend (List<MenstruationRecordEntity>, List<DailyLogEntity>) -> Unit,
    private val dataStore: DataStore<Preferences>,
    /** Reschedules the reminders with the imported settings. */
    private val onImported: suspend () -> Unit,
    private val iterations: Int = BackupCodec.ITERATIONS,
    /** The key derivation is slow on purpose: never on the main thread. */
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {

    suspend fun export(password: CharArray): ByteArray {
        val (records, logs) = readDatabase()
        val settings = dataStore.data.first().asMap()
            .filterKeys { !isDeviceOnly(it.name) }
            .mapKeys { it.key.name }
        return withContext(dispatcher) { BackupCodec.encode(BackupPayload(records, logs, settings), password, iterations = iterations) }
    }

    /** Throws [BackupFormatException] for a wrong password or a file that is not a Lottie copy; nothing changes then. */
    suspend fun import(bytes: ByteArray, password: CharArray) {
        val payload = withContext(dispatcher) { BackupCodec.decode(bytes, password) }
        replaceDatabase(payload.records, payload.logs)
        dataStore.edit { preferences ->
            val kept = preferences.asMap().filterKeys { isDeviceOnly(it.name) }
            preferences.clear()
            kept.forEach { (key, value) -> preferences.put(key.name, value) }
            payload.settings.filterKeys { !isDeviceOnly(it) }.forEach { (name, value) -> preferences.put(name, value) }
        }
        try {
            onImported()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The data is already replaced, so the import succeeded; the next app start reschedules the
            // reminders (REMINDERS §4). Do not log: settings are personal data.
        }
    }

    private fun isDeviceOnly(name: String): Boolean =
        name == APP_LOCK || name == HIDE_SEXUAL_CONTENT || name == LEGACY_LAST_RUN ||
            name.startsWith(LAST_RUN_PREFIX) || name.startsWith(UPDATE_PREFIX)

    @Suppress("UNCHECKED_CAST")
    private fun MutablePreferences.put(name: String, value: Any) {
        when (value) {
            is Boolean -> this[booleanPreferencesKey(name)] = value
            is Int -> this[intPreferencesKey(name)] = value
            is Long -> this[longPreferencesKey(name)] = value
            is Float -> this[floatPreferencesKey(name)] = value
            is Double -> this[doublePreferencesKey(name)] = value
            is String -> this[stringPreferencesKey(name)] = value
            is Set<*> -> this[stringSetPreferencesKey(name)] = value as Set<String>
        }
    }

    private companion object {
        // Keep in sync with PrivacyRepository, ReminderRepository and UpdateRepository.
        const val APP_LOCK = "app_lock_enabled"
        const val HIDE_SEXUAL_CONTENT = "hide_sexual_content"
        const val LEGACY_LAST_RUN = "reminders_last_run_epoch_day"
        const val LAST_RUN_PREFIX = "reminder_last_run_epoch_day_"
        const val UPDATE_PREFIX = "update_"
    }
}
