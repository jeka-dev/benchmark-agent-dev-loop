package com.example.notes

import android.app.Application
import androidx.datastore.preferences.preferencesDataStoreFile

class NotesApplication : Application() {

    val database: NotesDatabase by lazy { NotesDatabase.open(this) }

    val noteOrderStore: NoteOrderStore by lazy { NoteOrderStore.open(preferencesDataStoreFile("settings")) }
}
