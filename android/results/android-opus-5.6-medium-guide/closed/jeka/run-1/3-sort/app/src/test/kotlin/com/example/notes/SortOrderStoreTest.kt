package com.example.notes

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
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
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SortOrderStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    /** Opens the store on the same file each time, as when the application starts, and closes it. */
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
    fun isNewestAtFirst() = assertEquals(SortOrder.NEWEST, withStore { it.order.first() })

    @Test
    fun keepsTheOrderWhenReopened() {
        withStore { it.toggle() }
        assertEquals(SortOrder.A_Z, withStore { it.order.first() })
        withStore { it.toggle() }
        assertEquals(SortOrder.NEWEST, withStore { it.order.first() })
    }
}
