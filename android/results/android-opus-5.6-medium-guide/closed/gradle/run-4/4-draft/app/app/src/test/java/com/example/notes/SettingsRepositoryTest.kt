package com.example.notes

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.notes.data.SettingsRepository
import com.example.notes.data.SortOrder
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
import org.junit.runner.RunWith

/** The real DataStore, in a temporary file. */
@RunWith(AndroidJUnit4::class)
class SettingsRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    /** Opens the settings, as a new process would, and closes them after [block]. */
    private fun withSettings(block: suspend (SettingsRepository) -> Unit) = runBlocking {
        val job = Job()
        val dataStore = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + job),
            produceFile = { File(folder.root, "settings.preferences_pb") },
        )
        try {
            block(SettingsRepository(dataStore))
        } finally {
            job.cancelAndJoin()
        }
    }

    @Test
    fun `the order is newest at first`() = withSettings {
        assertEquals(SortOrder.NEWEST, it.sortOrder.first())
    }

    @Test
    fun `each switch changes the order`() = withSettings {
        it.switchSortOrder()
        assertEquals(SortOrder.ALPHABETICAL, it.sortOrder.first())
        it.switchSortOrder()
        assertEquals(SortOrder.NEWEST, it.sortOrder.first())
    }

    @Test
    fun `the order survives reopening the settings`() {
        withSettings { it.switchSortOrder() }
        withSettings { assertEquals(SortOrder.ALPHABETICAL, it.sortOrder.first()) }
    }
}
