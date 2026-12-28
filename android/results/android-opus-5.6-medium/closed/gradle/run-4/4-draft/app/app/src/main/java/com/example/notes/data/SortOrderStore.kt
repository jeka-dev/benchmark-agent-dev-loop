package com.example.notes.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

val Context.settings: DataStore<Preferences> by preferencesDataStore(
    name = "settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** Keeps the chosen order of the notes. */
class SortOrderStore(private val settings: DataStore<Preferences>) {

    val sortOrder: Flow<SortOrder> = settings.data
        // The notes must be shown even if the settings cannot be read.
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it.sortOrder() }

    suspend fun switch() {
        settings.edit { it[KEY] = it.sortOrder().next().name }
    }

    private fun Preferences.sortOrder() =
        SortOrder.entries.find { it.name == this[KEY] } ?: SortOrder.NEWEST

    private companion object {
        val KEY = stringPreferencesKey("sort_order")
    }
}
