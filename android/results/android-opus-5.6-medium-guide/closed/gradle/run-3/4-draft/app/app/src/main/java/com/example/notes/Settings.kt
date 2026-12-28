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

val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** The choices of the user, kept when the application is stopped. */
class Settings(private val dataStore: DataStore<Preferences>) {

    val sortOrder: Flow<SortOrder> = dataStore.data.map { it.sortOrder }.distinctUntilChanged()

    suspend fun switchSortOrder() {
        dataStore.edit { it[SORT_ORDER] = it.sortOrder.next().name }
    }

    private val Preferences.sortOrder: SortOrder
        get() = SortOrder.entries.find { it.name == this[SORT_ORDER] } ?: SortOrder.NEWEST

    private companion object {
        val SORT_ORDER = stringPreferencesKey("sort_order")
    }
}
