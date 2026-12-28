package com.example.notes

import android.content.Context
import androidx.test.core.app.ApplicationProvider.getApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking

/** The real storage of the application, in files, that can be closed and opened again as when it restarts. */
class Storage : AutoCloseable {

    private val context = getApplicationContext<Context>()
    private val settingsJob = Job()
    private val database = NotesDatabase.open(context)

    val repository = NotesRepository(
        database.notes(),
        Settings.open(context, CoroutineScope(Dispatchers.IO + settingsJob)),
    )

    override fun close() {
        database.close()
        runBlocking { settingsJob.cancelAndJoin() }
    }
}
