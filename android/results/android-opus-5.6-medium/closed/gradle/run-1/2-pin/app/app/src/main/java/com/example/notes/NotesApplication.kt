package com.example.notes

import android.app.Application
import com.example.notes.data.NotesDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class NotesApplication : Application() {
    val database: NotesDatabase by lazy { NotesDatabase.open(this) }

    /** For the writes, which must complete even when the screen is closed right after a tap. */
    val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
}
