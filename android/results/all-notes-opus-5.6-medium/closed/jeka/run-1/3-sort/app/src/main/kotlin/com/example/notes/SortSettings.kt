package com.example.notes

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** The order chosen by the user, stored in the preferences. */
class SortSettings(private val preferences: DataStore<Preferences>) {

    val order: Flow<SortOrder> = preferences.data.map { it.sortOrder() }.distinctUntilChanged()

    /** Switches to the next order. Based on the stored one, so that quick presses all count. */
    suspend fun switchOrder() {
        preferences.edit { it[SORT_ORDER] = it.sortOrder().next().name }
    }

    private fun Preferences.sortOrder(): SortOrder =
        SortOrder.entries.find { it.name == this[SORT_ORDER] } ?: SortOrder.NEWEST

    private companion object {
        val SORT_ORDER = stringPreferencesKey("sort_order")
    }
}
