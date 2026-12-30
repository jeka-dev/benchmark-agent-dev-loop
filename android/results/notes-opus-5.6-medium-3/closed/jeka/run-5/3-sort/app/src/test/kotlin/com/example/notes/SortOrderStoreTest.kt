package com.example.notes

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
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
import java.io.File

/** The real DataStore, in a file. */
class SortOrderStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `is the newest first by default`() = withStore { assertEquals(SortOrder.NEWEST, it.sortOrder.first()) }

    @Test
    fun `switches between the two orders`() = withStore {
        it.switch()
        assertEquals(SortOrder.ALPHABETICAL, it.sortOrder.first())
        it.switch()
        assertEquals(SortOrder.NEWEST, it.sortOrder.first())
    }

    @Test
    fun `keeps the choice when closed and opened again`() {
        withStore { it.switch() }
        withStore {
            assertEquals(SortOrder.ALPHABETICAL, it.sortOrder.first())
            it.switch()
        }
        withStore { assertEquals(SortOrder.NEWEST, it.sortOrder.first()) }
    }

    private fun withStore(block: suspend (SortOrderStore) -> Unit) = runBlocking {
        val job = Job()
        val preferences = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
            File(folder.root, "settings.preferences_pb")
        }
        block(SortOrderStore(preferences))
        job.cancelAndJoin() // closes the file
    }
}
