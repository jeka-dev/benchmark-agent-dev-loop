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

/** The single instance of the process. */
val Context.settings: DataStore<Preferences> by preferencesDataStore(
    name = "settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** Keeps the order chosen by the user. */
class SortOrderStore(private val settings: DataStore<Preferences>) {

    val sortOrder: Flow<SortOrder> = settings.data.map { it.sortOrder }.distinctUntilChanged()

    /** Switches to the other order, from the stored one: no press is lost, even when they are fast. */
    suspend fun toggle() {
        settings.edit { it[KEY] = it.sortOrder.next().name }
    }

    private val Preferences.sortOrder: SortOrder
        get() = SortOrder.entries.find { it.name == this[KEY] } ?: SortOrder.NEWEST

    private companion object {
        val KEY = stringPreferencesKey("sort_order")
    }
}
