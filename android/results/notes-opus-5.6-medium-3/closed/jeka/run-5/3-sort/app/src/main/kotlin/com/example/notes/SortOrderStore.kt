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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** The order chosen by the user, the newest first by default. */
class SortOrderStore(private val preferences: DataStore<Preferences>) {

    val sortOrder: Flow<SortOrder> = preferences.data.map { it.sortOrder() }.distinctUntilChanged()

    suspend fun switch() {
        preferences.edit { it[KEY] = it.sortOrder().next().name }
    }

    private fun Preferences.sortOrder() =
        SortOrder.entries.firstOrNull { it.name == this[KEY] } ?: SortOrder.NEWEST

    companion object {
        private val KEY = stringPreferencesKey("sort_order")

        /** To be called once per process: DataStore refuses two instances on the same file. */
        fun open(context: Context) = SortOrderStore(
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            ) { context.preferencesDataStoreFile("settings") },
        )
    }
}
