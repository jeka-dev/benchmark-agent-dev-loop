package com.example.notes

import android.content.Context
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The real DataStore, on a file. */
@RunWith(AndroidJUnit4::class)
class SortOrderStoreTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `is the newest first at the beginning`() = assertEquals(SortOrder.NEWEST, run { sortOrder.first() })

    @Test
    fun `keeps each choice when it is closed and opened again`() {
        run { switchToNext() }
        assertEquals(SortOrder.ALPHABETICAL, run { sortOrder.first() })
        run { switchToNext() }
        assertEquals(SortOrder.NEWEST, run { sortOrder.first() })
    }

    @Test
    fun `comes back to the newest first when the file is damaged`() {
        val file = context.preferencesDataStoreFile("settings")
        file.parentFile!!.mkdirs()
        file.writeText("damaged")
        assertEquals(SortOrder.NEWEST, run { sortOrder.first() })
    }

    /** Opens the store, as a new process does, and closes it after the action. */
    private fun <T> run(action: suspend SortOrderStore.() -> T): T = runBlocking {
        val job = Job()
        try {
            DataStoreSortOrderStore.open(context, CoroutineScope(Dispatchers.IO + job)).action()
        } finally {
            job.cancelAndJoin()
        }
    }
}
