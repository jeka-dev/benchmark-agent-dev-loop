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

/** Keeps the chosen order of the notes, which is [SortOrder.NEWEST] until the user changes it. */
class SortOrderStore(private val dataStore: DataStore<Preferences>) {

    val sortOrder: Flow<SortOrder> = dataStore.data
        // An unreadable preference must not prevent the notes from being shown.
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it.sortOrder() }
        .distinctUntilChanged()

    suspend fun switchToNext() {
        dataStore.edit { it[SORT_ORDER] = it.sortOrder().next().name }
    }

    private fun Preferences.sortOrder(): SortOrder =
        SortOrder.entries.find { it.name == this[SORT_ORDER] } ?: SortOrder.NEWEST

    private companion object {
        val SORT_ORDER = stringPreferencesKey("sort_order")
    }
}
