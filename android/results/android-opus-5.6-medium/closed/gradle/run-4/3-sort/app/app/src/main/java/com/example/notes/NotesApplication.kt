package com.example.notes

import android.app.Application
import com.example.notes.data.NotesDatabase
import com.example.notes.data.SortOrderStore
import com.example.notes.data.settings

class NotesApplication : Application() {
    val database: NotesDatabase by lazy { NotesDatabase.open(this) }
    val sortOrderStore: SortOrderStore by lazy { SortOrderStore(settings) }
}
