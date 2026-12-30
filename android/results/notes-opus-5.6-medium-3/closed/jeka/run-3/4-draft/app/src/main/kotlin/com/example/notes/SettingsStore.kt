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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** The choices of the user. */
interface SettingsStore {

    val sortOrder: Flow<SortOrder>

    suspend fun switchSortOrder()
}

class DataStoreSettings(private val dataStore: DataStore<Preferences>) : SettingsStore {

    override val sortOrder = dataStore.data.map { it.sortOrder() }.distinctUntilChanged()

    /** Reads and writes in a single transaction, so that quick presses are all taken into account. */
    override suspend fun switchSortOrder() {
        dataStore.edit { it[SORT_ORDER] = it.sortOrder().next().name }
    }

    companion object {
        private val SORT_ORDER = stringPreferencesKey("sort_order")

        private fun Preferences.sortOrder() =
            SortOrder.entries.find { it.name == this[SORT_ORDER] } ?: SortOrder.NEWEST

        /** To call once per process: DataStore allows a single instance per file, as long as [scope] is active. */
        fun open(
            context: Context,
            scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        ) = DataStoreSettings(
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = scope,
            ) { context.preferencesDataStoreFile("settings") }
        )
    }
}
