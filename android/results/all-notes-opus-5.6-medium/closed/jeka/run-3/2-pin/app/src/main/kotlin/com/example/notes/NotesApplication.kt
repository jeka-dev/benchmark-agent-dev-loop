package com.example.notes

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope

class NotesApplication : Application() {

    val database: NotesDatabase by lazy { NotesDatabase.open(this) }

    /** For the writes, which must complete even when the screen is closed meanwhile. */
    val writeScope: CoroutineScope = MainScope()
}
