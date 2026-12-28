package com.example.notes

import android.content.Context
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

/** The real DataStore, in a file, on the JVM. */
@RunWith(AndroidJUnit4::class)
class SortOrderStoreTest {

    @Test
    fun `is newest at first, and keeps the choice when closed and opened again`() = runBlocking {
        withStore {
            assertEquals(SortOrder.NEWEST, it.sortOrder.first())
            it.toggle()
            assertEquals(SortOrder.ALPHABETICAL, it.sortOrder.first())
        }
        withStore {
            assertEquals(SortOrder.ALPHABETICAL, it.sortOrder.first())
            it.toggle()
        }
        withStore { assertEquals(SortOrder.NEWEST, it.sortOrder.first()) }
    }

    /** Opens the store, then closes it: this is the end of its scope which releases the file. */
    private suspend fun withStore(block: suspend (SortOrderStore) -> Unit) {
        val job = Job()
        val context = ApplicationProvider.getApplicationContext<Context>()
        block(DataStoreSortOrderStore.open(context, CoroutineScope(Dispatchers.IO + job)))
        job.cancelAndJoin()
    }
}
