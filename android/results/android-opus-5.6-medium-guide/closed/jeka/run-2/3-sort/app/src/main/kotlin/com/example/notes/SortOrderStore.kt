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
import kotlinx.coroutines.flow.map

/** Keeps the order chosen by the user. */
interface SortOrderStore {

    val sortOrder: Flow<SortOrder>

    /** Switches to the other order. */
    suspend fun toggle()
}

class DataStoreSortOrderStore(private val dataStore: DataStore<Preferences>) : SortOrderStore {

    override val sortOrder: Flow<SortOrder> = dataStore.data.map { it.sortOrder() }

    override suspend fun toggle() {
        dataStore.edit { it[SORT_ORDER] = it.sortOrder().next().name }
    }

    private fun Preferences.sortOrder(): SortOrder =
        SortOrder.entries.find { it.name == this[SORT_ORDER] } ?: SortOrder.NEWEST

    companion object {
        private val SORT_ORDER = stringPreferencesKey("sort_order")

        /** To call once per process: DataStore refuses to have the same file opened twice. */
        fun open(
            context: Context,
            scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        ) = DataStoreSortOrderStore(
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = scope,
            ) { context.preferencesDataStoreFile("settings") },
        )
    }
}
