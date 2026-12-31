package com.example.notes

import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The storage of the order, with the real DataStore, in a file. */
class SortOrderStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "settings.preferences_pb") }

    @Test
    fun `is the newest first at first start`() = withStore { assertEquals(SortOrder.NEWEST, order.first()) }

    @Test
    fun `each toggle switches the order`() = withStore {
        toggle()
        assertEquals(SortOrder.ALPHABETICAL, order.first())
        toggle()
        assertEquals(SortOrder.NEWEST, order.first())
    }

    @Test
    fun `keeps the order when closed and opened again`() {
        withStore { toggle() }
        withStore { assertEquals(SortOrder.ALPHABETICAL, order.first()) }
    }

    @Test
    fun `starts again from the newest first when the file is corrupted`() {
        file.writeText("not preferences")
        withStore {
            assertEquals(SortOrder.NEWEST, order.first())
            toggle()
            assertEquals(SortOrder.ALPHABETICAL, order.first())
        }
    }

    /** Opens the store, then closes it: DataStore releases the file when its scope is completed. */
    private fun withStore(block: suspend SortOrderStore.() -> Unit) = runBlocking {
        val job = Job()
        try {
            SortOrderStore.open(CoroutineScope(Dispatchers.IO + job)) { file }.block()
        } finally {
            job.cancelAndJoin()
        }
    }
}
