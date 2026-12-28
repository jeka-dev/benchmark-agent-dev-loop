package com.example.notes

import android.app.Application
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile

/** Holds the single instances used by the application. */
class NotesApplication : Application() {

    val database: NotesDatabase by lazy { NotesDatabase.open(this) }

    val sortOrderStore: SortOrderStore by lazy {
        SortOrderStore(
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                produceFile = { preferencesDataStoreFile(SortOrderStore.FILE_NAME) },
            ),
        )
    }
}
