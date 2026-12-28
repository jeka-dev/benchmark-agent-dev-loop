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
class SortOrderStore(private val preferences: DataStore<Preferences>) {

    val sortOrder: Flow<SortOrder> = preferences.data.map { it.sortOrder() }.distinctUntilChanged()

    /** Switches to the next order, from the stored one. */
    suspend fun switch() {
        preferences.edit { it[SORT_ORDER] = it.sortOrder().next().name }
    }

    private fun Preferences.sortOrder(): SortOrder =
        SortOrder.entries.find { it.name == this[SORT_ORDER] } ?: SortOrder.NEWEST

    companion object {
        private val SORT_ORDER = stringPreferencesKey("sort_order")

        /** Only one can be open at a time: it is closed by the cancellation of the scope. */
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
