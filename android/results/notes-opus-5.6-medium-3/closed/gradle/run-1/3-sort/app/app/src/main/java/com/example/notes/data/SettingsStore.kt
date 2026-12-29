package com.example.notes.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class SettingsStore(private val dataStore: DataStore<Preferences>) {

    val sortOrder: Flow<SortOrder> = dataStore.data.map { it.sortOrder }.distinctUntilChanged()

    /** Switches to the next order, from the stored one: no press is lost when they are quick. */
    suspend fun switchSortOrder() {
        dataStore.edit { it[SORT_ORDER] = it.sortOrder.next().name }
    }

    private val Preferences.sortOrder: SortOrder
        get() = SortOrder.entries.find { it.name == this[SORT_ORDER] } ?: SortOrder.NEWEST

    private companion object {
        val SORT_ORDER = stringPreferencesKey("sort_order")
    }
}
