package com.example.notes

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** The order chosen by the user: [SortOrder.NEWEST] until there is a choice. */
class SortOrderStore(private val dataStore: DataStore<Preferences>) {

    val sortOrder: Flow<SortOrder> = dataStore.data.map { it.sortOrder() }.distinctUntilChanged()

    suspend fun toggle() {
        dataStore.edit { it[KEY] = it.sortOrder().next().name }
    }

    private fun Preferences.sortOrder() = SortOrder.entries.find { it.name == this[KEY] } ?: SortOrder.NEWEST

    private companion object {
        val KEY = stringPreferencesKey("sort_order")
    }
}
