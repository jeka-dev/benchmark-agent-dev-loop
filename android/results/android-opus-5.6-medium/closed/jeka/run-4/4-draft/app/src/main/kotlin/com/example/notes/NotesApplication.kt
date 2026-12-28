package com.example.notes

import android.app.Application

class NotesApplication : Application() {

    val repository: NotesRepository by lazy {
        NotesRepository(NotesDatabase.open(this).noteDao(), SortOrderStore.open(this))
    }
}
