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

/** Uses the real DataStore, with a file. */
class SortOrderStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    /** Opens the file, as each start of the application does, then closes it. */
    private fun <T> withStore(block: suspend (SortOrderStore) -> T): T = runBlocking {
        val job = Job()
        val dataStore = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
            folder.root.resolve("settings.preferences_pb")
        }
        try {
            block(SortOrderStore(dataStore))
        } finally {
            job.cancelAndJoin()
        }
    }

    @Test
    fun `the order is newest at first`() {
        assertEquals(SortOrder.NEWEST, withStore { it.sortOrder.first() })
    }

    @Test
    fun `the order is kept after reopening the file`() {
        withStore { it.toggle() }
        assertEquals(SortOrder.A_TO_Z, withStore { it.sortOrder.first() })

        withStore { it.toggle() }
        assertEquals(SortOrder.NEWEST, withStore { it.sortOrder.first() })
    }
}
