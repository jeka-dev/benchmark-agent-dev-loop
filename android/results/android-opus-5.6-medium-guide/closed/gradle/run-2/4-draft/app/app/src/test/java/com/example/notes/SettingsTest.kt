package com.example.notes

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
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

/** The real DataStore, in a file, on the plain JVM. */
class SettingsTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `the order is the newest first until switched, then alternates`() = runBlocking {
        withSettings {
            assertEquals(SortOrder.NEWEST, it.sortOrder.first())
            it.switchSortOrder()
            assertEquals(SortOrder.ALPHABETICAL, it.sortOrder.first())
            it.switchSortOrder()
            assertEquals(SortOrder.NEWEST, it.sortOrder.first())
        }
    }

    @Test
    fun `the order is kept when closed and opened again`() = runBlocking {
        withSettings { it.switchSortOrder() }
        withSettings {
            assertEquals(SortOrder.ALPHABETICAL, it.sortOrder.first())
            it.switchSortOrder()
        }
        withSettings { assertEquals(SortOrder.NEWEST, it.sortOrder.first()) }
    }

    @Test
    fun `an unknown stored order counts as the newest first`() = runBlocking {
        val dataStore = FakeDataStore()
        dataStore.edit { it[stringPreferencesKey("sort_order")] = "UNKNOWN" }
        assertEquals(SortOrder.NEWEST, Settings(dataStore).sortOrder.first())
    }

    private suspend fun withSettings(block: suspend (Settings) -> Unit) {
        val job = Job()
        val dataStore = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
            folder.root.resolve("settings.preferences_pb")
        }
        try {
            block(Settings(dataStore))
        } finally {
            job.cancelAndJoin() // Releases the file.
        }
    }
}
