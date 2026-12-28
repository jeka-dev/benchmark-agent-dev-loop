package com.example.notes

import android.app.Application
import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore

private val Context.settings by preferencesDataStore(
    name = "settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class NotesApplication : Application() {
    val database: NotesDatabase by lazy { NotesDatabase.open(this) }
    val sortOrderStore: SortOrderStore by lazy { SortOrderStore(settings) }
}
