package com.fernandoyz.lottie.data.dailylog

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.fernandoyz.lottie.domain.LogLayout
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Visible and hidden log cards in the settings DataStore, not in the database (DAILY_LOG §9.7).
 *
 * Keys (keep stable, they are the persisted format):
 * - `log_categories_visible` (String): visible [com.fernandoyz.lottie.domain.LogCategory] names in order, comma separated.
 * - `log_categories_hidden` (Set<String>): hidden names.
 *
 * Read and write failures are propagated to the caller.
 */
class LogLayoutRepository(private val dataStore: DataStore<Preferences>) {

    val layout: Flow<LogLayout> = dataStore.data.map { preferences ->
        LogLayout.fromStored(
            visibleNames = preferences[VISIBLE]?.split(SEPARATOR)?.filter { it.isNotEmpty() },
            hiddenNames = preferences[HIDDEN],
        )
    }

    suspend fun save(layout: LogLayout) {
        dataStore.edit {
            it[VISIBLE] = layout.visible.joinToString(SEPARATOR) { category -> category.name }
            it[HIDDEN] = layout.hidden.map { category -> category.name }.toSet()
        }
    }

    private companion object {
        const val SEPARATOR = ","
        val VISIBLE = stringPreferencesKey("log_categories_visible")
        val HIDDEN = stringSetPreferencesKey("log_categories_hidden")
    }
}
