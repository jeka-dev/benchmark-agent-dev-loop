package com.example.notes

import android.app.Application

class NotesApplication : Application() {

    val database: NotesDatabase by lazy { NotesDatabase.open(this) }

    val repository: NoteRepository by lazy { NoteRepository(database.noteDao()) }
}
