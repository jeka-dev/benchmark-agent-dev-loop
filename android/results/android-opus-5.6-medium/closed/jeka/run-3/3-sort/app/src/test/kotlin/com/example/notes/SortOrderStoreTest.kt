package com.example.notes

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.notes.data.DataStoreSortOrderStore
import com.example.notes.data.SortOrder
import com.example.notes.data.SortOrderStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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
    fun isTheNewestFirstAtFirst() = withStore { assertEquals(SortOrder.NEWEST, it.sortOrder.first()) }

    @Test
    fun keepsTheOrderWhenReopened() {
        withStore { it.switch() }
        withStore {
            assertEquals(SortOrder.ALPHABETICAL, it.sortOrder.first())
            it.switch()
        }
        withStore { assertEquals(SortOrder.NEWEST, it.sortOrder.first()) }
    }

    @Test
    fun countsEachOfSimultaneousSwitches() {
        withStore { store -> repeat(5) { launch(Dispatchers.Default) { store.switch() } } }
        withStore { assertEquals(SortOrder.ALPHABETICAL, it.sortOrder.first()) }
    }

    /** Opens the store, then closes it once [block] and what it launched are done, as when the process stops. */
    private fun withStore(block: suspend CoroutineScope.(SortOrderStore) -> Unit) = runBlocking {
        val job = Job()
        val dataStore = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
            folder.root.resolve("settings.preferences_pb")
        }
        coroutineScope { block(DataStoreSortOrderStore(dataStore)) }
        job.cancelAndJoin()
    }
}
