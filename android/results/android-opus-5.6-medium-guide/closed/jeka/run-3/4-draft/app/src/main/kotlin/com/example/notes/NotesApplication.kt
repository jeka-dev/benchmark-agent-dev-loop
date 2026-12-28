package com.example.notes

import android.app.Application

class NotesApplication : Application() {

    val database: NotesDatabase by lazy { NotesDatabase.open(this) }

    val repository: NotesRepository by lazy { NotesRepository(database.noteDao(), Settings.open(this)) }
}
