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

/** The real DataStore, on a file. */
class SortOrderStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `is newest at first, and each toggle is kept when opened again`() {
        assertEquals(SortOrder.NEWEST, withStore { sortOrder.first() })
        withStore { toggle() }
        assertEquals(SortOrder.ALPHABETICAL, withStore { sortOrder.first() })
        withStore { toggle() }
        assertEquals(SortOrder.NEWEST, withStore { sortOrder.first() })
    }

    /** Opens the store, as a start of the application does, then closes it. */
    private fun <T> withStore(block: suspend SortOrderStore.() -> T): T = runBlocking {
        val job = Job()
        val dataStore = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
            File(folder.root, "settings.preferences_pb")
        }
        try {
            DataStoreSortOrderStore(dataStore).block()
        } finally {
            job.cancelAndJoin()
        }
    }
}
