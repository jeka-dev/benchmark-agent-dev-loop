package com.example.notes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The rules of the notes, against the real Room database and DataStore, in files. */
@RunWith(AndroidJUnit4::class)
class NotesRepositoryTest {

    private lateinit var database: NotesDatabase
    private lateinit var repository: NotesRepository

    private lateinit var storeJob: Job

    @Before
    fun open() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = NotesDatabase.open(context)
        storeJob = SupervisorJob()
        repository = NotesRepository(
            database.noteDao(),
            SortOrderStore.open(context, CoroutineScope(Dispatchers.IO + storeJob)),
        )
    }

    @After
    fun close() {
        database.close()
        runBlocking { storeJob.cancelAndJoin() }
    }

    private suspend fun notes() = repository.sortedNotes.first().notes

    private suspend fun order() = repository.sortedNotes.first().order

    private suspend fun texts() = notes().map { it.text }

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
        repository.delete(notes().first())
        assertEquals(listOf("other", "same"), texts())
    }

    @Test
    fun aNoteAddedAfterTheDeletionOfTheNewestIsStillFirst() = runBlocking {
        listOf("one", "two").forEach { repository.add(it) }
        repository.delete(notes().first())
        repository.add("three")
        assertEquals(listOf("three", "one"), texts())
    }

    private suspend fun setPinned(text: String, pinned: Boolean) =
        repository.setPinned(notes().first { it.text == text }, pinned)

    @Test
    fun aNewNoteIsNotPinned() = runBlocking {
        repository.add("one")
        assertEquals(listOf(false), notes().map { it.pinned })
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
        val oldest = notes().last()
        repository.setPinned(oldest, true)
        assertEquals(listOf(oldest.id), notes().filter { it.pinned }.map { it.id })
    }

    @Test
    fun keepsTheNotesPinnedWhenTheDatabaseIsOpenedAgain() = runBlocking {
        listOf("one", "two").forEach { repository.add(it) }
        setPinned("one", true)
        close()
        open()
        assertEquals(listOf("one" to true, "two" to false), notes().map { it.text to it.pinned })
    }

    @Test
    fun switchesBetweenNewestAndAlphabeticalOrder() = runBlocking {
        listOf("b", "a", "c").forEach { repository.add(it) }
        assertEquals(SortOrder.NEWEST, order())
        assertEquals(listOf("c", "a", "b"), texts())

        repository.switchSortOrder()
        assertEquals(SortOrder.A_Z, order())
        assertEquals(listOf("a", "b", "c"), texts())

        repository.switchSortOrder()
        assertEquals(SortOrder.NEWEST, order())
        assertEquals(listOf("c", "a", "b"), texts())
    }

    @Test
    fun appliesTheAlphabeticalOrderToThePinnedNotesThenToTheOthers() = runBlocking {
        listOf("d", "B", "a", "C").forEach { repository.add(it) }
        setPinned("d", true)
        setPinned("B", true)
        repository.switchSortOrder()
        assertEquals(listOf("B", "d", "a", "C"), texts())

        repository.add("Apple")
        assertEquals(listOf("B", "d", "a", "Apple", "C"), texts())
    }

    @Test
    fun keepsTheSortOrderWhenTheApplicationIsStartedAgain() = runBlocking {
        listOf("a", "b").forEach { repository.add(it) }
        repository.switchSortOrder()
        close()
        open()
        assertEquals(SortOrder.A_Z, order())
        assertEquals(listOf("a", "b"), texts())
    }

    @Test
    fun keepsTheNotesWhenTheDatabaseIsOpenedAgain() = runBlocking {
        listOf("one", "two").forEach { repository.add(it) }
        close()
        open()
        assertEquals(listOf("two", "one"), texts())
    }
}
