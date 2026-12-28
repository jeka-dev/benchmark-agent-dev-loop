package com.example.notes

import android.app.Application

class NotesApplication : Application() {
    val database: NotesDatabase by lazy { NotesDatabase.open(this) }
    val settings: Settings by lazy { Settings(settingsDataStore) }
}
