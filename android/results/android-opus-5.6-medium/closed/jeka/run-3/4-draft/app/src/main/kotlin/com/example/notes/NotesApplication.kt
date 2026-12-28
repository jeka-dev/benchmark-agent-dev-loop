package com.example.notes

import android.app.Application
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.example.notes.data.DataStoreSortOrderStore
import com.example.notes.data.NotesDatabase
import com.example.notes.data.SortOrderStore

class NotesApplication : Application() {

    val database: NotesDatabase by lazy { NotesDatabase.open(this) }

    val sortOrderStore: SortOrderStore by lazy {
        DataStoreSortOrderStore(
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                produceFile = { preferencesDataStoreFile("settings") },
            ),
        )
    }
}
