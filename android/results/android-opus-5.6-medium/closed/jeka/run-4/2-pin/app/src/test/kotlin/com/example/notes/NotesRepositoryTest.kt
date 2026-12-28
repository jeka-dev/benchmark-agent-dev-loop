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

/** The rules of the notes, with the real Room database stored in a file. */
@RunWith(AndroidJUnit4::class)
class NotesRepositoryTest {

    private lateinit var database: NotesDatabase
    private lateinit var repository: NotesRepository

    @Before
    fun open() {
        database = NotesDatabase.open(ApplicationProvider.getApplicationContext<Context>())
        repository = NotesRepository(database.noteDao())
    }

    @After
    fun close() = database.close()

    private suspend fun texts() = repository.notes.first().map { it.text }

    @Test
    fun `is empty at first start`() = runBlocking {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `lists the newest first`() = runBlocking {
        listOf("one", "two", "three").forEach { repository.add(it) }
        assertEquals(listOf("three", "two", "one"), texts())
    }

    @Test
    fun `trims only the leading and trailing spaces`() = runBlocking {
        repository.add("  Buy  milk ")
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `ignores blank texts`() = runBlocking {
        listOf("", "   ", "\n\t ").forEach { repository.add(it) }
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `deletes only the given note, even with the same text`() = runBlocking {
        listOf("same", "other", "same").forEach { repository.add(it) }
        val newest = repository.notes.first().first()
        repository.delete(newest)
        assertEquals(listOf("other", "same"), texts())
    }

    @Test
    fun `a note added after deleting the newest is still first`() = runBlocking {
        listOf("one", "two").forEach { repository.add(it) }
        repository.delete(repository.notes.first().first())
        repository.add("three")
        assertEquals(listOf("three", "one"), texts())
    }

    private suspend fun setPinned(text: String, pinned: Boolean) =
        repository.setPinned(repository.notes.first().single { it.text == text }, pinned)

    @Test
    fun `a new note is not pinned`() = runBlocking {
        repository.add("one")
        assertEquals(listOf(false), repository.notes.first().map { it.pinned })
    }

    @Test
    fun `lists the pinned notes, then the others, the newest first in each group`() = runBlocking {
        listOf("one", "two", "three", "four").forEach { repository.add(it) }
        setPinned("three", true) // pinned before 'one', to check that the order of pinning doesn't matter
        setPinned("one", true)
        assertEquals(listOf("three", "one", "four", "two"), texts())
        repository.add("five")
        assertEquals(listOf("three", "one", "five", "four", "two"), texts())
    }

    @Test
    fun `an unpinned note goes back to its place`() = runBlocking {
        listOf("one", "two", "three").forEach { repository.add(it) }
        setPinned("two", true)
        assertEquals(listOf("two", "three", "one"), texts())
        setPinned("two", false)
        assertEquals(listOf("three", "two", "one"), texts())
    }

    @Test
    fun `keeps the notes pinned when the database is closed and opened again`() = runBlocking {
        listOf("one", "two").forEach { repository.add(it) }
        setPinned("one", true)
        close()
        open()
        assertEquals(listOf("one" to true, "two" to false), repository.notes.first().map { it.text to it.pinned })
    }

    @Test
    fun `keeps the notes when the database is closed and opened again`() = runBlocking {
        listOf("one", "two", "three").forEach { repository.add(it) }
        repository.delete(repository.notes.first()[1])
        close()
        open()
        assertEquals(listOf("three", "one"), texts())
    }
}
