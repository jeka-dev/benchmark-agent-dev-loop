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

/** Runs the real DataStore, with its file, on the JVM. */
@RunWith(AndroidJUnit4::class)
class SortOrderStoreTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    /** Opens the store as a start of the application does, and closes it at the end. */
    private suspend fun <T> withStore(block: suspend (SortOrderStore) -> T): T {
        val job = Job()
        try {
            return block(SortOrderStore(openSettings(context, CoroutineScope(Dispatchers.IO + job))))
        } finally {
            job.cancelAndJoin()
        }
    }

    @Test
    fun `is the newest first at first start`() = runBlocking {
        assertEquals(SortOrder.NEWEST, withStore { it.sortOrder.first() })
    }

    @Test
    fun `keeps the choice when closed and opened again`() = runBlocking {
        withStore { it.switch() }
        assertEquals(SortOrder.ALPHABETICAL, withStore { it.sortOrder.first() })
        withStore { it.switch() }
        assertEquals(SortOrder.NEWEST, withStore { it.sortOrder.first() })
    }
}
