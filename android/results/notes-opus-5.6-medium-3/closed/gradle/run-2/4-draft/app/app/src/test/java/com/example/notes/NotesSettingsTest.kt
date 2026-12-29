package com.example.notes

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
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

/** The real DataStore, in a file. */
class NotesSettingsTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `keeps the order when it is closed and opened again`() = runTest {
        withSettings {
            assertEquals(SortOrder.NEWEST, it.sortOrder.first())
            it.switchSortOrder()
        }
        withSettings {
            assertEquals(SortOrder.ALPHABETICAL, it.sortOrder.first())
            it.switchSortOrder()
        }
        withSettings { assertEquals(SortOrder.NEWEST, it.sortOrder.first()) }
    }

    private suspend fun withSettings(block: suspend (NotesSettings) -> Unit) {
        val job = Job()
        val dataStore = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
            File(folder.root, "settings.preferences_pb")
        }
        block(NotesSettings(dataStore))
        job.cancelAndJoin()
    }
}
