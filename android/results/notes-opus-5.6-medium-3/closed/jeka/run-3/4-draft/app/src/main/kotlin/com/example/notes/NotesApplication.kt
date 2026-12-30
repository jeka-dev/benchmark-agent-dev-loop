package com.example.notes

import android.app.Application

class NotesApplication : Application() {
    val database by lazy { NotesDatabase.open(this) }
    val settings by lazy { DataStoreSettings.open(this) }
}
