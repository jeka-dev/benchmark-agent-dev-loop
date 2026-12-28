package com.example.notes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The rules of the notes, with the real Room database and DataStore, stored in files. */
@RunWith(AndroidJUnit4::class)
class NotesRepositoryTest {

    private lateinit var database: NotesDatabase
    private lateinit var storeJob: Job
    private lateinit var repository: NotesRepository

    @Before
    fun open() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = NotesDatabase.open(context)
        storeJob = Job()
        val store = SortOrderStore.open(context, CoroutineScope(Dispatchers.IO + storeJob))
        repository = NotesRepository(database.noteDao(), store)
    }

    @After
    fun close() {
        database.close()
        runBlocking { storeJob.cancelAndJoin() }
    }

    private suspend fun order() = repository.sortedNotes.first().order

    private suspend fun texts() = repository.sortedNotes.first().notes.map { it.text }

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
        val newest = repository.sortedNotes.first().notes.first()
        repository.delete(newest)
        assertEquals(listOf("other", "same"), texts())
    }

    @Test
    fun `a note added after deleting the newest is still first`() = runBlocking {
        listOf("one", "two").forEach { repository.add(it) }
        repository.delete(repository.sortedNotes.first().notes.first())
        repository.add("three")
        assertEquals(listOf("three", "one"), texts())
    }

    private suspend fun setPinned(text: String, pinned: Boolean) =
        repository.setPinned(repository.sortedNotes.first().notes.single { it.text == text }, pinned)

    @Test
    fun `a new note is not pinned`() = runBlocking {
        repository.add("one")
        assertEquals(listOf(false), repository.sortedNotes.first().notes.map { it.pinned })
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
        assertEquals(listOf("one" to true, "two" to false), repository.sortedNotes.first().notes.map { it.text to it.pinned })
    }

    @Test
    fun `the order is the newest first, then switches at each press`() = runBlocking {
        assertEquals(SortOrder.NEWEST, order())
        repository.switchSortOrder()
        assertEquals(SortOrder.ALPHABETICAL, order())
        repository.switchSortOrder()
        assertEquals(SortOrder.NEWEST, order())
    }

    @Test
    fun `sorts alphabetically, ignoring case`() = runBlocking {
        listOf("banana", "Cherry", "apple", "Banana split", "Éclair", "date", "fig").forEach { repository.add(it) }
        repository.switchSortOrder()
        assertEquals(listOf("apple", "banana", "Banana split", "Cherry", "date", "Éclair", "fig"), texts())
        repository.switchSortOrder()
        assertEquals(listOf("fig", "date", "Éclair", "Banana split", "apple", "Cherry", "banana"), texts())
    }

    @Test
    fun `notes that differ only by case are the newest first in alphabetical order`() = runBlocking {
        listOf("milk", "MILK", "Milk").forEach { repository.add(it) }
        repository.switchSortOrder()
        assertEquals(listOf("Milk", "MILK", "milk"), texts())
    }

    @Test
    fun `the pinned notes come first in alphabetical order too`() = runBlocking {
        listOf("Zoo", "apple", "yak", "Bread").forEach { repository.add(it) }
        setPinned("yak", true)
        setPinned("Zoo", true)
        repository.switchSortOrder()
        assertEquals(listOf("yak", "Zoo", "apple", "Bread"), texts())
        repository.add("aardvark")
        assertEquals(listOf("yak", "Zoo", "aardvark", "apple", "Bread"), texts())
    }

    @Test
    fun `keeps the order when the application is stopped and started again`() = runBlocking {
        listOf("a", "b").forEach { repository.add(it) }
        repository.switchSortOrder()
        close()
        open()
        assertEquals(SortOrder.ALPHABETICAL, order())
        assertEquals(listOf("a", "b"), texts())
    }

    @Test
    fun `keeps the notes when the database is closed and opened again`() = runBlocking {
        listOf("one", "two", "three").forEach { repository.add(it) }
        repository.delete(repository.sortedNotes.first().notes[1])
        close()
        open()
        assertEquals(listOf("three", "one"), texts())
    }
}
