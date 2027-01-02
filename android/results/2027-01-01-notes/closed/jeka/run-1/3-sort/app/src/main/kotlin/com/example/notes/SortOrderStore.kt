package com.example.notes

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Keeps the chosen order. Create only one for a given file. */
class SortOrderStore(private val dataStore: DataStore<Preferences>) {

    val sortOrder: Flow<SortOrder> = dataStore.data.map { it.sortOrder() }.distinctUntilChanged()

    suspend fun switch() {
        dataStore.edit { it[KEY] = it.sortOrder().next().name }
    }

    private fun Preferences.sortOrder(): SortOrder =
        SortOrder.entries.find { it.name == this[KEY] } ?: SortOrder.NEWEST

    companion object {
        private val KEY = stringPreferencesKey("sort_order")

        fun open(context: Context) = SortOrderStore(
            PreferenceDataStoreFactory.create(
                // An unreadable file only loses the order: no reason to crash.
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                produceFile = { context.preferencesDataStoreFile("settings") },
            )
        )
    }
}
