package com.example.notes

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

/** Keeps the chosen order in the preferences. */
class SortOrderStore(private val preferences: DataStore<Preferences>) {

    /** The chosen order, the newest first by default, or if the preferences cannot be read. */
    val sortOrder: Flow<SortOrder> = preferences.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it.sortOrder() }
        .distinctUntilChanged()

    suspend fun toggle() {
        preferences.edit { it[KEY] = it.sortOrder().next().name }
    }

    private fun Preferences.sortOrder(): SortOrder =
        SortOrder.entries.find { it.name == this[KEY] } ?: SortOrder.NEWEST

    private companion object {
        val KEY = stringPreferencesKey("sort_order")
    }
}
