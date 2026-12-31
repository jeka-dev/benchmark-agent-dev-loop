package com.example.notes

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

interface SortOrderStore {

    val sortOrder: Flow<SortOrder>

    /** Switches to the next order. */
    suspend fun toggle()
}

class DataStoreSortOrderStore(private val dataStore: DataStore<Preferences>) : SortOrderStore {

    override val sortOrder: Flow<SortOrder> = dataStore.data.map { it.sortOrder() }.distinctUntilChanged()

    override suspend fun toggle() {
        dataStore.edit { it[KEY] = it.sortOrder().next().name }
    }

    private fun Preferences.sortOrder() =
        SortOrder.entries.firstOrNull { it.name == this[KEY] } ?: SortOrder.NEWEST

    private companion object {
        val KEY = stringPreferencesKey("sort_order")
    }
}
