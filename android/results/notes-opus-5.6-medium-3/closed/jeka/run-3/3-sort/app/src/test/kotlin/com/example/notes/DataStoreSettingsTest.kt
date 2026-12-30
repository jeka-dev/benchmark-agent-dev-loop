package com.example.notes

import android.content.Context
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The real DataStore, in a file, on the JVM. */
@RunWith(AndroidJUnit4::class)
class DataStoreSettingsTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    /** Opens the settings as a new process does: the file is released at the end. */
    private fun <T> withSettings(block: suspend (SettingsStore) -> T): T = runBlocking {
        val job = Job()
        try {
            block(DataStoreSettings.open(context, CoroutineScope(Dispatchers.IO + job)))
        } finally {
            job.cancelAndJoin()
        }
    }

    @Test
    fun `sorts by newest at first`() =
        assertEquals(SortOrder.NEWEST, withSettings { it.sortOrder.first() })

    @Test
    fun `keeps the sort order when opened again`() {
        withSettings { it.switchSortOrder() }
        assertEquals(SortOrder.A_TO_Z, withSettings { it.sortOrder.first() })
        withSettings { it.switchSortOrder() }
        assertEquals(SortOrder.NEWEST, withSettings { it.sortOrder.first() })
    }

    @Test
    fun `sorts by newest when the file is corrupted`() {
        context.preferencesDataStoreFile("settings").apply { parentFile!!.mkdirs() }.writeText("not preferences")
        assertEquals(SortOrder.NEWEST, withSettings { it.sortOrder.first() })
    }
}
