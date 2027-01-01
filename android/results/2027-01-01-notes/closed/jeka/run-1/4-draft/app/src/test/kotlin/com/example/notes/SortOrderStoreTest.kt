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

/** With a real DataStore, closed and reopened as when the application restarts. */
class SortOrderStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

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
    fun isNewestAtFirstThenSwitchesBetweenTheTwoOrders() = withStore { store ->
        assertEquals(SortOrder.NEWEST, store.sortOrder.first())
        store.switch()
        assertEquals(SortOrder.ALPHABETICAL, store.sortOrder.first())
        store.switch()
        assertEquals(SortOrder.NEWEST, store.sortOrder.first())
    }

    @Test
    fun theOrderIsKeptWhenTheStoreIsReopened() {
        withStore { it.switch() }
        assertEquals(SortOrder.ALPHABETICAL, withStore { it.sortOrder.first() })
        withStore { it.switch() }
        assertEquals(SortOrder.NEWEST, withStore { it.sortOrder.first() })
    }
}
