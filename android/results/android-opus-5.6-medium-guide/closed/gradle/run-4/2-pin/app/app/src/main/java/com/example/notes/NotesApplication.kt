package com.example.notes

import android.app.Application
import com.example.notes.data.NotesDatabase
import com.example.notes.data.NotesRepository

class NotesApplication : Application() {
    val repository: NotesRepository by lazy {
        NotesRepository(NotesDatabase.open(this).noteDao())
    }
}
