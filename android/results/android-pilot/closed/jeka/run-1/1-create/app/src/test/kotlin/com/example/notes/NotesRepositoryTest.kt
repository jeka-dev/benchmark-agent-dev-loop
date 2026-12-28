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
}
