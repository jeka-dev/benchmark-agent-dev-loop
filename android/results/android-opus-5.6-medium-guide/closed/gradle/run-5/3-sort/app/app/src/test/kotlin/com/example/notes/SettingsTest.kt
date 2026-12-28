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

/** The real DataStore file, on the JVM with Robolectric. */
@RunWith(AndroidJUnit4::class)
class SettingsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    /** Opens the settings, as one run of the application does, then closes them. */
    private fun <T> run(block: suspend (Settings) -> T): T = runBlocking {
        val job = Job()
        try {
            block(Settings.open(context, CoroutineScope(Dispatchers.IO + job)))
        } finally {
            job.cancelAndJoin()
        }
    }

    @Test
    fun keepsTheSortOrderWhenReopened() {
        assertEquals(SortOrder.NEWEST, run { it.sortOrder.first() })
        run { it.switchSortOrder() }
        assertEquals(SortOrder.ALPHABETICAL, run { it.sortOrder.first() })
        run { it.switchSortOrder() }
        assertEquals(SortOrder.NEWEST, run { it.sortOrder.first() })
    }

    @Test
    fun startsAgainFromNewestWhenTheFileIsDamaged() {
        context.preferencesDataStoreFile("settings").apply {
            parentFile!!.mkdirs()
            writeBytes(byteArrayOf(-1, -1, -1))
        }
        assertEquals(SortOrder.NEWEST, run { it.sortOrder.first() })
    }
}
