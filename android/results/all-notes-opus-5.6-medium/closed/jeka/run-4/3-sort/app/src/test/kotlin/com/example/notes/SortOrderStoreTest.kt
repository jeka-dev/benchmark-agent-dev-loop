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

    @Test
    fun `is newest at first, then each switch changes it`() = withStore {
        assertEquals(SortOrder.NEWEST, sortOrder.first())
        switchToNext()
        assertEquals(SortOrder.ALPHABETICAL, sortOrder.first())
        switchToNext()
        assertEquals(SortOrder.NEWEST, sortOrder.first())
    }

    @Test
    fun `keeps the order when it is closed and opened again`() {
        withStore { switchToNext() }
        withStore { assertEquals(SortOrder.ALPHABETICAL, sortOrder.first()) }
    }

    @Test
    fun `is newest when the file is corrupted`() {
        context.preferencesDataStoreFile("settings").apply {
            parentFile!!.mkdirs()
            writeText("not preferences")
        }
        withStore { assertEquals(SortOrder.NEWEST, sortOrder.first()) }
    }

    /** Opens the store, and closes it at the end. */
    private fun withStore(block: suspend SortOrderStore.() -> Unit) = runBlocking {
        val job = Job()
        SortOrderStore.open(context, CoroutineScope(Dispatchers.IO + job)).block()
        job.cancelAndJoin()
    }
}
