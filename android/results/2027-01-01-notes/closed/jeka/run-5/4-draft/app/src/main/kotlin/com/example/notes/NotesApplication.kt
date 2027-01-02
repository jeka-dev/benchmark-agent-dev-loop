package com.example.notes

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class NotesApplication : Application() {

    val database: NotesDatabase by lazy { NotesDatabase.open(this) }

    val sortOrderStore: SortOrderStore by lazy {
        SortOrderStore.open(this, CoroutineScope(Dispatchers.IO + SupervisorJob()))
    }
}
