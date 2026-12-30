package com.example.notes

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.notes.data.SettingsStore
import com.example.notes.data.SortOrder
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Uses the real DataStore, with a file. */
class SettingsStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `the order is the newest first at first`() = runTest {
        withStore { assertEquals(SortOrder.NEWEST, it.sortOrder.first()) }
    }

    @Test
    fun `the order is kept when the store is opened again`() = runTest {
        withStore { it.switchSortOrder() }
        withStore {
            assertEquals(SortOrder.ALPHABETICAL, it.sortOrder.first())
            it.switchSortOrder()
        }
        withStore { assertEquals(SortOrder.NEWEST, it.sortOrder.first()) }
    }

    /** Opens the store, then closes it: only one can be open for a file. */
    private suspend fun withStore(block: suspend (SettingsStore) -> Unit) {
        val job = Job()
        val dataStore = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
            File(folder.root, "settings.preferences_pb")
        }
        block(SettingsStore(dataStore))
        job.cancelAndJoin()
    }
}
