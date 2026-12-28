package com.example.notes

import android.app.Application

class NotesApplication : Application() {
    /** The only instance of the database in the process. */
    val database: NotesDatabase by lazy { NotesDatabase.open(this) }
}
