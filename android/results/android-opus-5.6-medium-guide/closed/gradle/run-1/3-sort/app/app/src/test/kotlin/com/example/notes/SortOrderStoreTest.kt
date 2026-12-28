package com.example.notes

import android.content.Context
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The real DataStore, in a file, on the JVM. */
@RunWith(RobolectricTestRunner::class)
class SortOrderStoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    /** Opens the store, then closes it, as a run of the application does. */
    private fun run(block: suspend SortOrderStore.() -> Unit) = runBlocking {
        val job = Job()
        try {
            SortOrderStore.open(context, CoroutineScope(Dispatchers.IO + job)).block()
        } finally {
            job.cancelAndJoin()
        }
    }

    @Test
    fun `is the newest first at first, then switches at each press`() = run {
        assertEquals(SortOrder.NEWEST, sortOrder.first())
        switchToNext()
        assertEquals(SortOrder.ALPHABETICAL, sortOrder.first())
        switchToNext()
        assertEquals(SortOrder.NEWEST, sortOrder.first())
    }

    @Test
    fun `keeps the choice when it is closed and opened again`() {
        run { switchToNext() }
        run { assertEquals(SortOrder.ALPHABETICAL, sortOrder.first()) }
    }

    @Test
    fun `starts again from the newest first when the file is damaged`() {
        context.preferencesDataStoreFile("settings").apply {
            parentFile?.mkdirs()
            writeText("damaged")
        }
        run { assertEquals(SortOrder.NEWEST, sortOrder.first()) }
    }
}
