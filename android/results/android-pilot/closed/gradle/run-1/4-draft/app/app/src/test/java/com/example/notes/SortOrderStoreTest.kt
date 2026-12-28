package com.example.notes

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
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

/** Runs the real DataStore, on a file. */
class SortOrderStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    /** Opens the file, runs [block], then closes it, as when the application is stopped. */
    private fun <T> withStore(block: suspend (SortOrderStore) -> T): T = runBlocking {
        val job = Job()
        val dataStore = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
            File(folder.root, "settings.preferences_pb")
        }
        try {
            block(SortOrderStore(dataStore))
        } finally {
            job.cancelAndJoin()
        }
    }

    @Test
    fun `the order is newest at first, then each switch changes it`() = withStore { store ->
        assertEquals(SortOrder.NEWEST, store.sortOrder.first())
        store.switch()
        assertEquals(SortOrder.ALPHABETICAL, store.sortOrder.first())
        store.switch()
        assertEquals(SortOrder.NEWEST, store.sortOrder.first())
    }

    @Test
    fun `the order is kept when the store is closed and opened again`() {
        withStore { it.switch() }
        assertEquals(SortOrder.ALPHABETICAL, withStore { it.sortOrder.first() })
    }
}
