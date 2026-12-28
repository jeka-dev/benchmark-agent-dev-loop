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

/** The rules of the notes, against the real Room database, in a file. */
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
    fun isEmptyAtFirstStart() = runBlocking {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun listsTheNewestFirst() = runBlocking {
        listOf("one", "two", "three").forEach { repository.add(it) }
        assertEquals(listOf("three", "two", "one"), texts())
    }

    @Test
    fun trimsTheTextButKeepsItsInnerSpaces() = runBlocking {
        repository.add("  Buy  milk \n")
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun ignoresBlankTexts() = runBlocking {
        listOf("", "   ", "\n\t ").forEach { repository.add(it) }
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun deletesOnlyTheGivenNote() = runBlocking {
        listOf("same", "other", "same").forEach { repository.add(it) }
        repository.delete(repository.notes.first().first())
        assertEquals(listOf("other", "same"), texts())
    }

    @Test
    fun aNoteAddedAfterTheDeletionOfTheNewestIsStillFirst() = runBlocking {
        listOf("one", "two").forEach { repository.add(it) }
        repository.delete(repository.notes.first().first())
        repository.add("three")
        assertEquals(listOf("three", "one"), texts())
    }

    @Test
    fun keepsTheNotesWhenTheDatabaseIsOpenedAgain() = runBlocking {
        listOf("one", "two").forEach { repository.add(it) }
        close()
        open()
        assertEquals(listOf("two", "one"), texts())
    }
}
