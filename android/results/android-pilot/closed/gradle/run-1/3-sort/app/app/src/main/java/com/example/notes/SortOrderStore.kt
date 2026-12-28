package com.example.notes

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** There must be a single DataStore for the file, which this property guarantees. */
val Context.settings: DataStore<Preferences> by preferencesDataStore(
    name = "settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** Keeps the chosen order of the notes. */
class SortOrderStore(private val dataStore: DataStore<Preferences>) {

    val sortOrder: Flow<SortOrder> = dataStore.data.map { it.sortOrder }.distinctUntilChanged()

    suspend fun switch() {
        dataStore.edit { it[KEY] = it.sortOrder.next().name }
    }

    private val Preferences.sortOrder: SortOrder
        get() = SortOrder.entries.find { it.name == this[KEY] } ?: SortOrder.NEWEST

    private companion object {
        val KEY = stringPreferencesKey("sort_order")
    }
}
