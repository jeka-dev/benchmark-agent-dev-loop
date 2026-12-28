package com.example.notes

import android.app.Application

class NotesApplication : Application() {

    /** Single instance for the process, as Room and DataStore require. */
    val repository: NotesRepository by lazy {
        NotesRepository(NotesDatabase.open(this).noteDao(), SortOrderStore.open(this))
    }
}
