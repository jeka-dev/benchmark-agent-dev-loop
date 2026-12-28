package com.example.notes

import android.app.Application

class NotesApplication : Application() {

    /** The single instance used by the application. */
    val database: NotesDatabase by lazy { NotesDatabase.open(this) }
}
