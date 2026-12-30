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

/** The real DataStore, in a file. */
class SortOrderStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `the order is newest at first`() = runBlocking {
        assertEquals(SortOrder.NEWEST, withStore { sortOrder.first() })
    }

    @Test
    fun `the order is kept when the store is opened again`() = runBlocking {
        withStore { toggle() }
        assertEquals(SortOrder.A_TO_Z, withStore { sortOrder.first() })

        withStore { toggle() }
        assertEquals(SortOrder.NEWEST, withStore { sortOrder.first() })
    }

    /** Opens the store, then closes it, as when the application is stopped. */
    private suspend fun <T> withStore(block: suspend SortOrderStore.() -> T): T {
        val job = Job()
        val dataStore = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
            folder.root.resolve("settings.preferences_pb")
        }
        return try {
            SortOrderStore(dataStore).block()
        } finally {
            job.cancelAndJoin()
        }
    }
}
