package com.example.notes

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

/** The storage of the order, with the real DataStore in a file. */
class SortOrderStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    /** Opens the store, as at each start of the application, then closes it. */
    private fun <T> withStore(block: suspend (SortOrderStore) -> T): T = runBlocking {
        val job = Job()
        try {
            block(SortOrderStore.open(folder.root.resolve("settings.preferences_pb"), CoroutineScope(Dispatchers.IO + job)))
        } finally {
            job.cancelAndJoin()
        }
    }

    private fun storedOrder() = withStore { it.sortOrder.first() }

    @Test
    fun `is newest at first`() = assertEquals(SortOrder.NEWEST, storedOrder())

    @Test
    fun `keeps each choice when closed and opened again`() {
        withStore { it.switchToNext() }
        assertEquals(SortOrder.ALPHABETICAL, storedOrder())
        withStore { it.switchToNext() }
        assertEquals(SortOrder.NEWEST, storedOrder())
    }

    @Test
    fun `is newest when the file is corrupted`() {
        folder.root.resolve("settings.preferences_pb").writeBytes(byteArrayOf(-1, -1, -1))
        assertEquals(SortOrder.NEWEST, storedOrder())
    }
}
