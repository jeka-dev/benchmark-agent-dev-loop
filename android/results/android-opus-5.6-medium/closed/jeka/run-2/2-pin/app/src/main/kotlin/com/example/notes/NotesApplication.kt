package com.example.notes

import android.app.Application

class NotesApplication : Application() {

    /** Single instance for the process, as Room requires to notify the changes. */
    val repository: NotesRepository by lazy { NotesRepository(NotesDatabase.open(this).noteDao()) }
}
