package com.example.notes

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.notes.data.SortOrder
import com.example.notes.data.SortOrderStore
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

    /** Opens the store on the same file each time, and closes it after [block]. */
    private fun withStore(block: suspend (SortOrderStore) -> Unit) = runBlocking {
        val job = Job()
        val settings = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
            File(folder.root, "settings.preferences_pb")
        }
        block(SortOrderStore(settings))
        job.cancelAndJoin()
    }

    @Test
    fun `is newest at first`() = withStore {
        assertEquals(SortOrder.NEWEST, it.sortOrder.first())
    }

    @Test
    fun `each switch changes to the other order`() = withStore {
        it.switch()
        assertEquals(SortOrder.ALPHABETICAL, it.sortOrder.first())
        it.switch()
        assertEquals(SortOrder.NEWEST, it.sortOrder.first())
    }

    @Test
    fun `keeps the order when closed and opened again`() {
        withStore { it.switch() }
        withStore { assertEquals(SortOrder.ALPHABETICAL, it.sortOrder.first()) }
    }
}
