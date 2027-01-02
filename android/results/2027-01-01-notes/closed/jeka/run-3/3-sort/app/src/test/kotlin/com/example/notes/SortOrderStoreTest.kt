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

@RunWith(AndroidJUnit4::class)
class SortOrderStoreTest {

    /** Opens the store, as at the start of the application, then closes it. */
    private suspend fun <T> withStore(block: suspend (SortOrderStore) -> T): T {
        val job = Job()
        val context = ApplicationProvider.getApplicationContext<Context>()
        try {
            return block(SortOrderStore.open(context, CoroutineScope(Dispatchers.IO + job)))
        } finally {
            job.cancelAndJoin()
        }
    }

    @Test
    fun `is the newest first by default, and switches at each call`() = runBlocking {
        withStore { store ->
            assertEquals(SortOrder.NEWEST, store.order.first())
            store.switch()
            assertEquals(SortOrder.ALPHABETICAL, store.order.first())
            store.switch()
            assertEquals(SortOrder.NEWEST, store.order.first())
        }
    }

    @Test
    fun `keeps the choice when it is closed and opened again`() = runBlocking {
        withStore { it.switch() }
        assertEquals(SortOrder.ALPHABETICAL, withStore { it.order.first() })
    }
}
