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

/** The real DataStore, in a file, on the plain JVM. */
class SettingsTest {

    @get:Rule
    val folder = TemporaryFolder()

    /** Runs [block] as one start of the application: the file is closed at the end. */
    private fun start(block: suspend (Settings) -> Unit) = runBlocking {
        val job = Job()
        val dataStore = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
            File(folder.root, "settings.preferences_pb")
        }
        try {
            block(Settings(dataStore))
        } finally {
            job.cancelAndJoin()
        }
    }

    @Test
    fun `the order is the newest first at first, and is kept after each restart`() {
        start { settings ->
            assertEquals(SortOrder.NEWEST, settings.sortOrder.first())
            settings.switchSortOrder()
            assertEquals(SortOrder.A_TO_Z, settings.sortOrder.first())
        }
        start { settings ->
            assertEquals(SortOrder.A_TO_Z, settings.sortOrder.first())
            settings.switchSortOrder()
        }
        start { settings -> assertEquals(SortOrder.NEWEST, settings.sortOrder.first()) }
    }
}
