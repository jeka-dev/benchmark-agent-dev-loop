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

/** Keeps the chosen order of the notes. */
class SortOrderStore(private val dataStore: DataStore<Preferences>) {

    val sortOrder: Flow<SortOrder> = dataStore.data.map { it.sortOrder() }.distinctUntilChanged()

    /** Switches from the stored order, so that quick presses are all taken into account. */
    suspend fun switchToNext() {
        dataStore.edit { it[KEY] = it.sortOrder().next().name }
    }

    private fun Preferences.sortOrder() =
        SortOrder.entries.find { it.name == this[KEY] } ?: SortOrder.NEWEST

    companion object {
        private val KEY = stringPreferencesKey("sort_order")

        /** To call once per process: DataStore refuses to open the same file twice. */
        fun open(
            context: Context,
            scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        ) = SortOrderStore(
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = scope,
            ) { context.preferencesDataStoreFile("settings") }
        )
    }
}
