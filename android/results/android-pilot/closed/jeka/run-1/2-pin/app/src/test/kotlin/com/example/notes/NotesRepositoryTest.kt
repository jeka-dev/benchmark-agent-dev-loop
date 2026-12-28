package com.example.notes

import androidx.test.core.app.ApplicationProvider.getApplicationContext
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Tests the rules of the notes on a real Room database, stored in a file. */
@RunWith(AndroidJUnit4::class)
class NotesRepositoryTest {

    private var database = NotesDatabase.open(getApplicationContext())
    private var repository = NotesRepository(database.notes())

    @After
    fun close() = database.close()

    private suspend fun notes() = repository.notes.first()

    private suspend fun texts() = notes().map { it.text }

    private fun reopen() {
        database.close()
        database = NotesDatabase.open(getApplicationContext())
        repository = NotesRepository(database.notes())
    }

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
    fun `trims the text, keeping inner spaces`() = runBlocking {
        repository.add("  Buy  milk \n")
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `ignores a blank text`() = runBlocking {
        listOf("", "   ", "\n\t ").forEach { repository.add(it) }
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `deletes only the given note, even among identical ones`() = runBlocking {
        listOf("same", "other", "same").forEach { repository.add(it) }
        val (newest, other, oldest) = notes()
        repository.delete(newest)
        assertEquals(listOf(other, oldest), notes())
    }

    @Test
    fun `keeps notes, deletions and order once reopened`() = runBlocking {
        listOf("one", "two", "three").forEach { repository.add(it) }
        repository.delete(notes().first())
        reopen()
        assertEquals(listOf("two", "one"), texts())
        repository.add("four")
        assertEquals(listOf("four", "two", "one"), texts())
    }

    private suspend fun setPinned(text: String, pinned: Boolean) =
        repository.setPinned(notes().single { it.text == text }, pinned)

    @Test
    fun `a new note is not pinned`() = runBlocking {
        repository.add("one")
        assertEquals(listOf(false), notes().map { it.pinned })
    }

    @Test
    fun `lists the pinned notes first, the newest first in each group`() = runBlocking {
        listOf("one", "two", "three", "four").forEach { repository.add(it) }
        // The order of pinning does not matter
        setPinned("three", true)
        setPinned("one", true)
        assertEquals(listOf("three", "one", "four", "two"), texts())
        repository.add("five")
        assertEquals(listOf("three", "one", "five", "four", "two"), texts())
    }

    @Test
    fun `an unpinned note goes back to its place`() = runBlocking {
        listOf("one", "two", "three").forEach { repository.add(it) }
        setPinned("two", true)
        setPinned("two", false)
        assertEquals(listOf("three", "two", "one"), texts())
        assertEquals(listOf(false, false, false), notes().map { it.pinned })
    }

    @Test
    fun `keeps notes pinned once reopened`() = runBlocking {
        listOf("one", "two").forEach { repository.add(it) }
        setPinned("one", true)
        reopen()
        assertEquals(listOf("one" to true, "two" to false), notes().map { it.text to it.pinned })
    }
}
