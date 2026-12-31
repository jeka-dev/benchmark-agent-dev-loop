package com.example.notes

import android.app.Application
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile

class NotesApplication : Application() {

    val database: NotesDatabase by lazy { NotesDatabase.open(this) }

    private val preferences by lazy {
        PreferenceDataStoreFactory.create(
            // A damaged file must not prevent the application from starting
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            produceFile = { preferencesDataStoreFile("settings") },
        )
    }

    val repository: NoteRepository by lazy { NoteRepository(database.noteDao(), SortSettings(preferences)) }
}
