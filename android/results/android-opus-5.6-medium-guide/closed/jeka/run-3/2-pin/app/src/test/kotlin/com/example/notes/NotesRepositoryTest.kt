package com.example.notes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The rules, checked against the real Room database, stored in a file. */
@RunWith(AndroidJUnit4::class)
class NotesRepositoryTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)
    private var repository = NotesRepository(database.noteDao())

    @After
    fun close() = database.close()

    private fun reopen() {
        database.close()
        database = NotesDatabase.open(context)
        repository = NotesRepository(database.noteDao())
    }

    private suspend fun texts() = repository.notes.first().map { it.text }

    @Test
    fun `is empty at first start`() = runBlocking {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `trims the text but keeps its inner spaces`() = runBlocking {
        repository.add("  Buy  milk ")
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `ignores a blank text`() = runBlocking {
        repository.add("")
        repository.add("  \n\t ")
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `lists the newest first`() = runBlocking {
        listOf("b", "c", "a").forEach { repository.add(it) }
        assertEquals(listOf("a", "c", "b"), texts())
    }

    @Test
    fun `deletes only the given note, even among identical ones`() = runBlocking {
        listOf("same", "other", "same").forEach { repository.add(it) }
        val before = repository.notes.first()
        repository.delete(before[0])
        assertEquals(before.drop(1), repository.notes.first())
    }

    @Test
    fun `keeps notes, deletions and order when the database is reopened`() = runBlocking {
        listOf("one", "two", "three").forEach { repository.add(it) }
        repository.delete(repository.notes.first().first())
        reopen()
        assertEquals(listOf("two", "one"), texts())
        repository.add("four")
        assertEquals(listOf("four", "two", "one"), texts())
    }

    private suspend fun setPinned(text: String, pinned: Boolean) =
        repository.setPinned(repository.notes.first().single { it.text == text }, pinned)

    @Test
    fun `a new note is not pinned`() = runBlocking {
        repository.add("one")
        assertEquals(listOf(false), repository.notes.first().map { it.pinned })
    }

    @Test
    fun `lists the pinned notes first, the newest first in each group`() = runBlocking {
        listOf("one", "two", "three", "four").forEach { repository.add(it) }
        // The order of creation counts, not the order of pinning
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
        assertEquals(listOf("two", "three", "one"), texts())
        setPinned("two", false)
        assertEquals(listOf("three", "two", "one"), texts())
    }

    @Test
    fun `pins only the given note, even among identical ones`() = runBlocking {
        repeat(2) { repository.add("same") }
        val oldest = repository.notes.first().last()
        repository.setPinned(oldest, true)
        assertEquals(listOf(oldest.id), repository.notes.first().filter { it.pinned }.map { it.id })
    }

    @Test
    fun `keeps notes pinned when the database is reopened`() = runBlocking {
        listOf("one", "two").forEach { repository.add(it) }
        setPinned("one", true)
        reopen()
        assertEquals(listOf("one" to true, "two" to false), repository.notes.first().map { it.text to it.pinned })
    }
}
