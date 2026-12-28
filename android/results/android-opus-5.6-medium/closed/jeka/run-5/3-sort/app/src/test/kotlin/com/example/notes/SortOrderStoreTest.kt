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

@RunWith(RobolectricTestRunner::class)
class SortOrderStoreTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `is the newest first, until it is changed`() = withStore {
        assertEquals(SortOrder.NEWEST, order.first())
        toggle()
        assertEquals(SortOrder.ALPHABETICAL, order.first())
        toggle()
        assertEquals(SortOrder.NEWEST, order.first())
    }

    @Test
    fun `keeps the order when it is closed and opened again`() {
        withStore { toggle() }
        withStore { assertEquals(SortOrder.ALPHABETICAL, order.first()) }
    }

    @Test
    fun `goes back to the newest first when its file is corrupted`() {
        context.preferencesDataStoreFile("settings").apply { parentFile!!.mkdirs() }.writeText("not preferences")
        withStore { assertEquals(SortOrder.NEWEST, order.first()) }
    }

    /** Opens the store on its file, and closes it at the end, as when the application is stopped. */
    private fun withStore(test: suspend SortOrderStore.() -> Unit) = runBlocking {
        val job = Job()
        try {
            SortOrderStore.open(context, CoroutineScope(Dispatchers.IO + job)).test()
        } finally {
            job.cancelAndJoin()
        }
    }
}
