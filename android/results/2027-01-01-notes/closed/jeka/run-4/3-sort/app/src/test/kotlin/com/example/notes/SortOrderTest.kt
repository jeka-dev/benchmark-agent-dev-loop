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

/** The order, and the real DataStore in a file, without any Android class. */
class SortOrderTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `alphabetical order ignores case, and knows accents`() {
        assertEquals(
            listOf("apple", "Banana", "cherry", "éclair", "Zoo"),
            sorted("Zoo", "éclair", "cherry", "apple", "Banana"),
        )
    }

    @Test
    fun `notes that differ only by case stay the newest first`() {
        assertEquals(listOf("MILK", "milk", "Milk"), sorted("MILK", "milk", "Milk"))
        assertEquals(listOf("Milk", "milk", "MILK"), sorted("Milk", "milk", "MILK"))
    }

    @Test
    fun `keeps the order when it is opened again`() {
        val file = File(folder.root, "settings.preferences_pb")
        withStore(file) {
            assertEquals(SortOrder.NEWEST, it.sortOrder.first())
            it.toggle()
        }
        withStore(file) {
            assertEquals(SortOrder.ALPHABETICAL, it.sortOrder.first())
            it.toggle()
        }
        withStore(file) { assertEquals(SortOrder.NEWEST, it.sortOrder.first()) }
    }

    private fun sorted(vararg newestFirst: String): List<String> =
        newestFirst.mapIndexed { i, text -> Note(id = 100L - i, text = text) }
            .sortedBy(SortOrder.ALPHABETICAL)
            .map { it.text }

    /** Closes the file at the end, as when the application stops. */
    private fun withStore(file: File, block: suspend (SortOrderStore) -> Unit) = runBlocking {
        val job = Job()
        block(SortOrderStore(PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { file }))
        job.cancelAndJoin()
    }
}
