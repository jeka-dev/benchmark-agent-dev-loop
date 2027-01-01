package com.example.notes

import android.app.Application

class NotesApplication : Application() {

    val repository by lazy { NoteRepository(NoteDatabase.open(this).noteDao(), SortOrderStore.open(this)) }
}
