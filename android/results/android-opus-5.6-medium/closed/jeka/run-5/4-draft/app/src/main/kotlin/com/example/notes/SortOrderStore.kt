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
class SortOrderStore(private val preferences: DataStore<Preferences>) {

    val order: Flow<SortOrder> = preferences.data.map { it.order() }.distinctUntilChanged()

    suspend fun toggle() {
        preferences.edit {
            it[KEY] = when (it.order()) {
                SortOrder.NEWEST -> SortOrder.ALPHABETICAL
                SortOrder.ALPHABETICAL -> SortOrder.NEWEST
            }.name
        }
    }

    companion object {
        private val KEY = stringPreferencesKey("sort_order")

        private fun Preferences.order() = SortOrder.entries.find { it.name == this[KEY] } ?: SortOrder.NEWEST

        /** To call once per process: DataStore refuses to open the same file twice. */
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
