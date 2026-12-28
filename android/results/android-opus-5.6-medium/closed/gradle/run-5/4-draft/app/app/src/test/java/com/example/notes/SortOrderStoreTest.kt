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

/** The real DataStore, in a file. */
class SortOrderStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `is the newest first by default, and each toggle switches`() = withStore {
        assertEquals(SortOrder.NEWEST, sortOrder.first())
        toggle()
        assertEquals(SortOrder.A_TO_Z, sortOrder.first())
        toggle()
        assertEquals(SortOrder.NEWEST, sortOrder.first())
    }

    @Test
    fun `the choice survives closing and reopening`() {
        withStore { toggle() }
        withStore { assertEquals(SortOrder.A_TO_Z, sortOrder.first()) }
    }

    /** Opens the store, as a start of the application does, then closes it. */
    private fun withStore(block: suspend SortOrderStore.() -> Unit) = runBlocking {
        val job = Job()
        val preferences = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
            File(folder.root, "settings.preferences_pb")
        }
        SortOrderStore(preferences).block()
        job.cancelAndJoin()
    }
}
