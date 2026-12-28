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

/** The order chosen by the user, kept when the application is stopped. */
interface SortOrderStore {

    val sortOrder: Flow<SortOrder>

    suspend fun switchToNext()
}

class DataStoreSortOrderStore(private val dataStore: DataStore<Preferences>) : SortOrderStore {

    override val sortOrder: Flow<SortOrder> =
        dataStore.data.map { SortOrder.ofKey(it[SORT_ORDER]) }.distinctUntilChanged()

    override suspend fun switchToNext() {
        dataStore.edit { it[SORT_ORDER] = SortOrder.ofKey(it[SORT_ORDER]).next().key }
    }

    companion object {
        private val SORT_ORDER = stringPreferencesKey("sort_order")

        /** To call once per process: DataStore refuses to open the same file twice. */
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
