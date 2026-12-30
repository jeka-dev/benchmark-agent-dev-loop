package com.example.notes

import android.app.Application
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class NotesApplication : Application() {

    val database: NotesDatabase by lazy { NotesDatabase.open(this) }

    val sortOrderStore: SortOrderStore by lazy {
        SortOrderStore.open(preferencesDataStoreFile("settings"), CoroutineScope(Dispatchers.IO + SupervisorJob()))
    }
}
