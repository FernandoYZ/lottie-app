package com.fernandoyz.lottie.data.updates

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.fernandoyz.lottie.domain.AppVersion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * app-updates: the monthly check for a new version, in the same Preferences DataStore as the other settings.
 *
 * Keys (keep stable, they are the persisted format; all start with "update_", which the backup leaves out):
 * - `update_check_enabled` (Boolean): on by default.
 * - `update_available_version` (String): the newest version the last check found.
 * - `update_notified_version` (String): the last one announced with a notification.
 *
 * Read and write failures are propagated to the caller.
 */
class UpdateRepository(
    private val dataStore: DataStore<Preferences>,
    /** The installed version; null when it is unknown, and then nothing is ever newer. */
    private val installed: AppVersion?,
    private val source: ReleaseSource,
    /** Starts or cancels the monthly check. */
    private val onEnabledChanged: (Boolean) -> Unit = {},
) {
    val enabled: Flow<Boolean> = dataStore.data.map { it[ENABLED] ?: true }.distinctUntilChanged()

    /** The version to offer; null when the installed one is up to date or the check is off. */
    val available: Flow<AppVersion?> = dataStore.data.map(::availableIn).distinctUntilChanged()

    suspend fun setEnabled(enabled: Boolean) {
        dataStore.edit { it[ENABLED] = enabled }
        onEnabledChanged(enabled)
    }

    /** Asks for the published versions. Returns the one to announce, or null when there is none or it already was. */
    suspend fun check(): AppVersion? {
        if (!enabled.first()) return null
        val newest = source.versions().maxOrNull()
        dataStore.edit { if (newest == null) it.remove(AVAILABLE) else it[AVAILABLE] = newest.toString() }
        val preferences = dataStore.data.first()
        return availableIn(preferences)?.takeIf { it.toString() != preferences[NOTIFIED] }
    }

    suspend fun markNotified(version: AppVersion) {
        dataStore.edit { it[NOTIFIED] = version.toString() }
    }

    private fun availableIn(preferences: Preferences): AppVersion? {
        if (preferences[ENABLED] == false || installed == null) return null
        return preferences[AVAILABLE]?.let(AppVersion::parse)?.takeIf { it > installed }
    }

    private companion object {
        val ENABLED = booleanPreferencesKey("update_check_enabled")
        val AVAILABLE = stringPreferencesKey("update_available_version")
        val NOTIFIED = stringPreferencesKey("update_notified_version")
    }
}
