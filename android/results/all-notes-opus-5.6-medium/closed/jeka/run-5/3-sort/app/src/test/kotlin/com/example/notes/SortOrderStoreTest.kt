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

/** The real DataStore, in a file. */
@RunWith(AndroidJUnit4::class)
class SortOrderStoreTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    /** Opens the store, as at the start of the application, and closes it at the end. */
    private fun <T> withStore(block: suspend (SortOrderStore) -> T): T = runBlocking {
        val job = Job()
        try {
            block(SortOrderStore.open(context, CoroutineScope(Dispatchers.IO + job)))
        } finally {
            job.cancelAndJoin()
        }
    }

    @Test
    fun `is newest at first`() {
        assertEquals(SortOrder.NEWEST, withStore { it.sortOrder.first() })
    }

    @Test
    fun `keeps the choice when closed and opened again`() {
        withStore { it.toggle() }
        assertEquals(SortOrder.ALPHABETICAL, withStore { it.sortOrder.first() })
        withStore { it.toggle() }
        assertEquals(SortOrder.NEWEST, withStore { it.sortOrder.first() })
    }

    @Test
    fun `falls back to newest when the file is corrupted`() {
        context.preferencesDataStoreFile("settings").apply { parentFile!!.mkdirs() }.writeText("not a preferences file")
        assertEquals(SortOrder.NEWEST, withStore { it.sortOrder.first() })
    }
}
