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

/** The choices of the user, kept in a Preferences DataStore. */
class Settings(private val dataStore: DataStore<Preferences>) {

    val sortOrder: Flow<SortOrder> = dataStore.data.map { it.sortOrder }.distinctUntilChanged()

    /** Switches to the other order, from the stored one: quick presses are all counted. */
    suspend fun switchSortOrder() {
        dataStore.edit { it[SORT_ORDER] = it.sortOrder.next().name }
    }

    companion object {
        private val SORT_ORDER = stringPreferencesKey("sort_order")

        private val Preferences.sortOrder: SortOrder
            get() = SortOrder.entries.find { it.name == this[SORT_ORDER] } ?: SortOrder.NEWEST

        /** Opens the settings. Only one instance may be open at a time, until [scope] is cancelled. */
        fun open(
            context: Context,
            scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        ) = Settings(
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = scope,
            ) { context.preferencesDataStoreFile("settings") },
        )
    }
}
