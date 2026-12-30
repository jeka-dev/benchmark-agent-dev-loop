package com.example.notes

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Uses the real DataStore, in a file. */
class SortOrderStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    /** Runs [block] with the file opened, then closes it, as stopping the application does. */
    private fun withDataStore(block: suspend (DataStore<Preferences>) -> Unit) = runBlocking {
        val job = Job()
        val dataStore = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
            File(folder.root, "settings.preferences_pb")
        }
        block(dataStore)
        job.cancelAndJoin()
    }

    @Test
    fun isNewestAtFirstThenSwitchesBetweenTheTwoOrders() = withDataStore {
        val store = SortOrderStore(it)
        assertEquals(SortOrder.NEWEST, store.sortOrder.first())
        store.switchToNext()
        assertEquals(SortOrder.A_TO_Z, store.sortOrder.first())
        store.switchToNext()
        assertEquals(SortOrder.NEWEST, store.sortOrder.first())
    }

    @Test
    fun theChoiceSurvivesReopening() {
        withDataStore { SortOrderStore(it).switchToNext() }
        withDataStore { assertEquals(SortOrder.A_TO_Z, SortOrderStore(it).sortOrder.first()) }
    }

    @Test
    fun anUnknownStoredOrderIsNewest() = withDataStore {
        it.edit { preferences -> preferences[stringPreferencesKey("sort_order")] = "OTHER" }
        assertEquals(SortOrder.NEWEST, SortOrderStore(it).sortOrder.first())
    }

    @Test
    fun anUnreadableFileMeansNewest() = runBlocking {
        val unreadable = object : DataStore<Preferences> {
            override val data: Flow<Preferences> = flow { throw IOException() }
            override suspend fun updateData(transform: suspend (Preferences) -> Preferences) =
                throw IOException()
        }
        assertEquals(SortOrder.NEWEST, SortOrderStore(unreadable).sortOrder.first())
    }
}
