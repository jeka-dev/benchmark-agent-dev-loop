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

/** Keeps the order chosen by the user. */
interface SortOrderStore {

    val sortOrder: Flow<SortOrder>

    /** Switches to the next order. */
    suspend fun switch()
}

class DataStoreSortOrderStore(private val dataStore: DataStore<Preferences>) : SortOrderStore {

    override val sortOrder: Flow<SortOrder> = dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it.sortOrder() }
        .distinctUntilChanged()

    // The order is read in the transaction, so that quick presses each count.
    override suspend fun switch() {
        dataStore.edit { it[KEY] = it.sortOrder().next().name }
    }

    private fun Preferences.sortOrder(): SortOrder =
        SortOrder.entries.find { it.name == this[KEY] } ?: SortOrder.NEWEST

    private companion object {
        val KEY = stringPreferencesKey("sort_order")
    }
}
