package com.example.notes

import android.app.Application

class NotesApplication : Application() {

    val repository by lazy { NotesRepository(NotesDatabase.open(this).notes(), Settings.open(this)) }
}
