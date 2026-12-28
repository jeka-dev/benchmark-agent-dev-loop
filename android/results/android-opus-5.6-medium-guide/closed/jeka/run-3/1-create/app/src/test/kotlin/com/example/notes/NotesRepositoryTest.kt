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
}
