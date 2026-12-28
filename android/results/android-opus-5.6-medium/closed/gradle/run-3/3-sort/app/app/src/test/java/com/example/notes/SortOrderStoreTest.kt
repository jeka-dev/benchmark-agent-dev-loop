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

class SortOrderStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `the order is the newest first at first`() {
        assertEquals(SortOrder.NEWEST, withStore { sortOrder.first() })
    }

    @Test
    fun `the order is kept when the store is opened again`() {
        withStore { switchToNext() }
        assertEquals(SortOrder.ALPHABETICAL, withStore { sortOrder.first() })
        withStore { switchToNext() }
        assertEquals(SortOrder.NEWEST, withStore { sortOrder.first() })
    }

    /** Opens the store on the same file each time, and closes it, as a run of the application. */
    private fun <T> withStore(block: suspend SortOrderStore.() -> T): T = runBlocking {
        val job = Job()
        val preferences = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
            File(folder.root, "settings.preferences_pb")
        }
        try {
            SortOrderStore(preferences).block()
        } finally {
            job.cancelAndJoin()
        }
    }
}
