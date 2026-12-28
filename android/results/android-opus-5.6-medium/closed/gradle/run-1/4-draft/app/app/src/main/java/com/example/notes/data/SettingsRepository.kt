package com.example.notes.data

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class SettingsRepository(private val dataStore: DataStore<Preferences>) {

    val sortOrder: Flow<SortOrder> = dataStore.data.map { it.sortOrder }.distinctUntilChanged()

    suspend fun switchSortOrder() {
        dataStore.edit { it[SORT_ORDER] = it.sortOrder.next.name }
    }

    companion object {
        private val SORT_ORDER = stringPreferencesKey("sort_order")

        private val Preferences.sortOrder: SortOrder
            get() = SortOrder.entries.find { it.name == this[SORT_ORDER] } ?: SortOrder.NEWEST

        /** There must be a single instance at a time for a given file. */
        fun open(scope: CoroutineScope, file: () -> File) = SettingsRepository(
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = scope,
                produceFile = file,
            ),
        )
    }
}
