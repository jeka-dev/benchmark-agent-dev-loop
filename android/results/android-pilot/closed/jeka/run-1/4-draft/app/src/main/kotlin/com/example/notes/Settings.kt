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

/** The choices of the user, kept with DataStore. */
class Settings(private val store: DataStore<Preferences>) {

    val sortOrder: Flow<SortOrder> = store.data.map { it.sortOrder }

    suspend fun switchSortOrder() {
        store.edit { it[SORT_ORDER] = it.sortOrder.next().name }
    }

    companion object {
        private val SORT_ORDER = stringPreferencesKey("sort_order")

        private val Preferences.sortOrder
            get() = SortOrder.entries.find { it.name == this[SORT_ORDER] } ?: SortOrder.NEWEST

        /** Only one instance may be open at a time: it is closed by cancelling [scope]. */
        fun open(
            context: Context,
            scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        ) = Settings(
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = scope,
            ) { context.preferencesDataStoreFile("settings") }
        )
    }
}
