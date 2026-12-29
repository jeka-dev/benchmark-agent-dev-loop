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

/** The real DataStore, in a temporary file. */
class SortOrderStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `is the newest first at first`() = assertEquals(SortOrder.NEWEST, session { sortOrder.first() })

    @Test
    fun `switches at each press`() = session {
        toggle()
        assertEquals(SortOrder.ALPHABETICAL, sortOrder.first())
        toggle()
        assertEquals(SortOrder.NEWEST, sortOrder.first())
    }

    @Test
    fun `keeps the choice when it is closed and opened again`() {
        session { toggle() }
        assertEquals(SortOrder.ALPHABETICAL, session { sortOrder.first() })
        session { toggle() }
        assertEquals(SortOrder.NEWEST, session { sortOrder.first() })
    }

    /** Opens the file, runs the block, then closes the file, as when the application is stopped. */
    private fun <T> session(block: suspend SortOrderStore.() -> T): T = runBlocking {
        val job = Job()
        val dataStore = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
            File(folder.root, "settings.preferences_pb")
        }
        try {
            SortOrderStore(dataStore).block()
        } finally {
            job.cancelAndJoin()
        }
    }
}
