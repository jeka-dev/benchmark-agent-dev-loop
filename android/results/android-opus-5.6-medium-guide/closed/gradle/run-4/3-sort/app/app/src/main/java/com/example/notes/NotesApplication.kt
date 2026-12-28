package com.example.notes

import android.app.Application
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.example.notes.data.NotesDatabase
import com.example.notes.data.NotesRepository
import com.example.notes.data.SettingsRepository

class NotesApplication : Application() {
    val notesRepository: NotesRepository by lazy {
        NotesRepository(NotesDatabase.open(this).noteDao())
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                produceFile = { preferencesDataStoreFile("settings") },
            ),
        )
    }
}
