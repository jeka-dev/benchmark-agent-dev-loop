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

/** The actual DataStore, in a file. */
class SortSettingsTest {

    @get:Rule
    val folder = TemporaryFolder()

    /** Opens the file, then closes it, as a start and a stop of the application. */
    private fun <T> withSettings(block: suspend (SortSettings) -> T): T = runBlocking {
        val job = Job()
        val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
            folder.root.resolve("settings.preferences_pb")
        }
        try {
            block(SortSettings(store))
        } finally {
            job.cancelAndJoin()
        }
    }

    @Test
    fun isNewestAtFirst() {
        assertEquals(SortOrder.NEWEST, withSettings { it.order.first() })
    }

    @Test
    fun choiceIsKeptWhenReopened() {
        withSettings { it.switchOrder() }
        assertEquals(SortOrder.ALPHABETICAL, withSettings { it.order.first() })
        withSettings { it.switchOrder() }
        assertEquals(SortOrder.NEWEST, withSettings { it.order.first() })
    }

    @Test
    fun unknownStoredOrderIsIgnored() = runBlocking {
        val preferences = FakePreferences()
        preferences.edit { it[stringPreferencesKey("sort_order")] = "OTHER" }
        assertEquals(SortOrder.NEWEST, SortSettings(preferences).order.first())
    }
}
