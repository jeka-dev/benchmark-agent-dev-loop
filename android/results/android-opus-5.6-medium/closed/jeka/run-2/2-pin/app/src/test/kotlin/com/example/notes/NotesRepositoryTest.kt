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

    private suspend fun setPinned(text: String, pinned: Boolean) =
        repository.setPinned(repository.notes.first().first { it.text == text }, pinned)

    @Test
    fun aNewNoteIsNotPinned() = runBlocking {
        repository.add("one")
        assertEquals(listOf(false), repository.notes.first().map { it.pinned })
    }

    @Test
    fun listsThePinnedNotesThenTheOthersTheNewestFirstInEachGroup() = runBlocking {
        listOf("one", "two", "three", "four").forEach { repository.add(it) }
        // Pinned in the reverse order: the age of the note counts, not the time it was pinned
        setPinned("three", true)
        setPinned("one", true)
        assertEquals(listOf("three", "one", "four", "two"), texts())

        repository.add("five")
        assertEquals(listOf("three", "one", "five", "four", "two"), texts())
    }

    @Test
    fun anUnpinnedNoteGoesBackToItsPlace() = runBlocking {
        listOf("one", "two", "three").forEach { repository.add(it) }
        setPinned("two", true)
        assertEquals(listOf("two", "three", "one"), texts())
        setPinned("two", false)
        assertEquals(listOf("three", "two", "one"), texts())
    }

    @Test
    fun pinsOnlyTheGivenNoteAmongThoseWithTheSameText() = runBlocking {
        repeat(2) { repository.add("same") }
        val oldest = repository.notes.first().last()
        repository.setPinned(oldest, true)
        assertEquals(listOf(oldest.id), repository.notes.first().filter { it.pinned }.map { it.id })
    }

    @Test
    fun keepsTheNotesPinnedWhenTheDatabaseIsOpenedAgain() = runBlocking {
        listOf("one", "two").forEach { repository.add(it) }
        setPinned("one", true)
        close()
        open()
        assertEquals(listOf("one" to true, "two" to false), repository.notes.first().map { it.text to it.pinned })
    }

    @Test
    fun keepsTheNotesWhenTheDatabaseIsOpenedAgain() = runBlocking {
        listOf("one", "two").forEach { repository.add(it) }
        close()
        open()
        assertEquals(listOf("two", "one"), texts())
    }
}
