package com.example.notes.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class SettingsRepository(private val dataStore: DataStore<Preferences>) {
    val sortOrder: Flow<SortOrder> = dataStore.data
        // Unreadable settings must not prevent showing the notes.
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it.sortOrder() }
        .distinctUntilChanged()

    /** Switches to the next order, from the stored one, so that quick presses all count. */
    suspend fun switchSortOrder() {
        dataStore.edit { it[SORT_ORDER] = it.sortOrder().next().name }
    }

    private fun Preferences.sortOrder(): SortOrder =
        SortOrder.entries.find { it.name == this[SORT_ORDER] } ?: SortOrder.NEWEST

    private companion object {
        val SORT_ORDER = stringPreferencesKey("sort_order")
    }
}
