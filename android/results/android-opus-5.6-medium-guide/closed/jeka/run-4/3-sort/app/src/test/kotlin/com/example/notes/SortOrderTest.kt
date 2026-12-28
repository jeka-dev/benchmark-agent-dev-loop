package com.example.notes

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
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
import java.io.File

/** The orders, and the real DataStore, in a file, without any Android class. */
class SortOrderTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `alphabetical order ignores case`() {
        assertEquals(listOf("apple", "Banana", "cherry", "Date"), alphabetical("Date", "cherry", "apple", "Banana"))
    }

    @Test
    fun `alphabetical order puts accented letters next to the plain ones`() {
        assertEquals(listOf("eclair", "Étude", "fig", "Zoo"), alphabetical("Zoo", "Étude", "fig", "eclair"))
    }

    @Test
    fun `alphabetical order puts the newest first when only the case differs`() {
        assertEquals(listOf("MILK", "milk", "Milk"), alphabetical("Milk", "milk", "MILK"))
    }

    @Test
    fun `the pinned notes come first in both orders`() {
        val notes = listOf(
            Note(1, "b", pinned = true), Note(2, "D"), Note(3, "A", pinned = true), Note(4, "c"), Note(5, "e", pinned = true),
        )
        assertEquals(listOf("e", "A", "b", "c", "D"), SortOrder.NEWEST.sort(notes).map { it.text })
        assertEquals(listOf("A", "b", "e", "c", "D"), SortOrder.ALPHABETICAL.sort(notes).map { it.text })
    }

    @Test
    fun `the choice is newest at first, and is kept when the store is closed and opened again`() {
        withStore { assertEquals(SortOrder.NEWEST, it.sortOrder.first()) }
        withStore { it.switch() }
        withStore {
            assertEquals(SortOrder.ALPHABETICAL, it.sortOrder.first())
            it.switch()
        }
        withStore { assertEquals(SortOrder.NEWEST, it.sortOrder.first()) }
    }

    /** Sorts notes added in the given order. */
    private fun alphabetical(vararg texts: String) =
        SortOrder.ALPHABETICAL.sort(texts.mapIndexed { i, text -> Note(i + 1L, text) }).map { it.text }

    private fun withStore(block: suspend (SortOrderStore) -> Unit) = runBlocking {
        val job = Job()
        val dataStore = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
            File(folder.root, "settings.preferences_pb")
        }
        try {
            block(DataStoreSortOrderStore(dataStore))
        } finally {
            job.cancelAndJoin() // releases the file
        }
    }
}
