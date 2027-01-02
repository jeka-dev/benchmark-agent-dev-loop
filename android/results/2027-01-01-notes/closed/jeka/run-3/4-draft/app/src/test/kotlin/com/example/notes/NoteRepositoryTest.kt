package com.example.notes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NoteRepositoryTest {

    private lateinit var database: NoteDatabase
    private lateinit var repository: NoteRepository
    private val sortOrderStore = SortOrderStore.open(ApplicationProvider.getApplicationContext<Context>())

    @Before
    fun open() {
        database = NoteDatabase.open(ApplicationProvider.getApplicationContext<Context>())
        repository = NoteRepository(database.noteDao(), sortOrderStore)
    }

    @After
    fun close() = database.close()

    private suspend fun notes() = repository.notes.first().notes

    private suspend fun texts() = notes().map { it.text }

    @Test
    fun `is empty at first start`() = runBlocking {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `trims the text, and keeps its inner spaces`() = runBlocking {
        repository.add("  Buy  milk \n")
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `ignores a blank text`() = runBlocking {
        repository.add("")
        repository.add("  \n\t")
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `lists the newest first, also after a deletion`() = runBlocking {
        repository.add("one")
        repository.add("two")
        repository.delete(notes().first())
        repository.add("three")
        assertEquals(listOf("three", "one"), texts())
    }

    @Test
    fun `deletes only the given note among identical ones`() = runBlocking {
        repeat(2) { repository.add("same") }
        val (newest, oldest) = notes()
        repository.delete(newest)
        assertEquals(listOf(oldest), notes())
    }

    private suspend fun togglePin(text: String) =
        repository.togglePin(notes().single { it.text == text })

    @Test
    fun `lists the pinned notes, then the others, the newest first in each group`() = runBlocking {
        listOf("one", "two", "three", "four").forEach { repository.add(it) }
        // Pinned in this order, to check that the time of pinning does not matter
        togglePin("three")
        togglePin("one")
        assertEquals(listOf("three", "one", "four", "two"), texts())
        repository.add("five")
        assertEquals(listOf("three", "one", "five", "four", "two"), texts())
    }

    @Test
    fun `lists the notes in the chosen order, the pinned ones first`() = runBlocking {
        listOf("banana", "Cherry", "apple", "Date").forEach { repository.add(it) }
        togglePin("Cherry")
        togglePin("banana")
        repository.switchSortOrder()
        assertEquals(SortOrder.ALPHABETICAL, repository.notes.first().order)
        assertEquals(listOf("banana", "Cherry", "apple", "Date"), texts())
        repository.switchSortOrder()
        assertEquals(SortOrder.NEWEST, repository.notes.first().order)
        assertEquals(listOf("Cherry", "banana", "Date", "apple"), texts())
    }

    @Test
    fun `puts an unpinned note back in its place`() = runBlocking {
        listOf("one", "two", "three").forEach { repository.add(it) }
        togglePin("two")
        togglePin("two")
        assertEquals(listOf("three", "two", "one"), texts())
        assertEquals(emptyList<Note>(), notes().filter { it.pinned })
    }

    @Test
    fun `keeps the pinned notes when the database is closed and opened again`() = runBlocking {
        repository.add("one")
        repository.add("two")
        togglePin("one")
        close()
        open()
        assertEquals(listOf("one" to true, "two" to false), notes().map { it.text to it.pinned })
    }

    @Test
    fun `keeps the notes when the database is closed and opened again`() = runBlocking {
        repository.add("one")
        repository.add("two")
        close()
        open()
        assertEquals(listOf("two", "one"), texts())
    }
}
