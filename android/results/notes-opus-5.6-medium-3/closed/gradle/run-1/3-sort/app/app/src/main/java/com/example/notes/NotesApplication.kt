package com.example.notes

import android.app.Application
import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import com.example.notes.data.NotesDatabase
import com.example.notes.data.SettingsStore

val Context.settingsDataStore by preferencesDataStore(
    name = "settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class NotesApplication : Application() {
    val database: NotesDatabase by lazy { NotesDatabase.open(this) }
    val settings: SettingsStore by lazy { SettingsStore(settingsDataStore) }
}
