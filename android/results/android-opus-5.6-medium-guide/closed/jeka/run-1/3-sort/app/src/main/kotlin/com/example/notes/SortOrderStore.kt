package com.example.notes

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Keeps the order chosen by the user. */
class SortOrderStore(private val preferences: DataStore<Preferences>) {

    val order: Flow<SortOrder> = preferences.data.map { it.sortOrder() }.distinctUntilChanged()

    /** Reads and writes in a single transaction, so that quick presses are all taken into account. */
    suspend fun toggle() {
        preferences.edit { it[KEY] = it.sortOrder().next().name }
    }

    private fun Preferences.sortOrder(): SortOrder =
        SortOrder.entries.firstOrNull { it.name == this[KEY] } ?: SortOrder.NEWEST

    companion object {
        const val FILE_NAME = "settings"
        private val KEY = stringPreferencesKey("sort_order")
    }
}
