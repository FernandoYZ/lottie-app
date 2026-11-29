package com.fernandoyz.lottie.data.privacy

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Privacy settings in the same Preferences DataStore as the setup (SECURITY §1).
 *
 * Keys (keep stable, they are the persisted format): `app_lock_enabled` and `hide_sexual_content` (Boolean), off by default.
 * Read and write failures are propagated to the caller.
 */
class PrivacyRepository(private val dataStore: DataStore<Preferences>) {

    val appLockEnabled: Flow<Boolean> = dataStore.data.map { it[APP_LOCK_ENABLED] ?: false }.distinctUntilChanged()

    suspend fun setAppLockEnabled(enabled: Boolean) {
        dataStore.edit { it[APP_LOCK_ENABLED] = enabled }
    }

    /** "Ocultar contenido sexual" (SECURITY §5): hides, never deletes. Off by default. */
    val hideSexualContent: Flow<Boolean> = dataStore.data.map { it[HIDE_SEXUAL_CONTENT] ?: false }.distinctUntilChanged()

    suspend fun setHideSexualContent(hide: Boolean) {
        dataStore.edit { it[HIDE_SEXUAL_CONTENT] = hide }
    }

    private companion object {
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val HIDE_SEXUAL_CONTENT = booleanPreferencesKey("hide_sexual_content")
    }
}
