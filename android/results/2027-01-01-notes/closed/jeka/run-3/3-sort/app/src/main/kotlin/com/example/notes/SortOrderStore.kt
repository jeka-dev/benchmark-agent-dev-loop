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

/** Keeps the order chosen by the user. */
class SortOrderStore(private val dataStore: DataStore<Preferences>) {

    val order: Flow<SortOrder> = dataStore.data.map { it.order() }.distinctUntilChanged()

    /** Switches from the stored order, so that quick presses are all taken into account. */
    suspend fun switch() {
        dataStore.edit { it[KEY] = it.order().next().name }
    }

    private fun Preferences.order() = SortOrder.entries.find { it.name == this[KEY] } ?: SortOrder.NEWEST

    companion object {
        private val KEY = stringPreferencesKey("sort_order")

        /** To open only once at a time, as DataStore requires: the end of the scope closes it. */
        fun open(
            context: Context,
            scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        ) = SortOrderStore(
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = scope,
            ) { context.preferencesDataStoreFile("settings") },
        )
    }
}
