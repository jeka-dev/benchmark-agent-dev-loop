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

/** The real Room database, in a file, on the JVM. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)

    @After
    fun tearDown() = database.close()

    @Test
    fun `is empty at first`() = assertEquals(emptyList<String>(), texts())

    @Test
    fun `lists the newest first`() {
        insert("One", "Two", "Three")
        assertEquals(listOf("Three", "Two", "One"), texts())
    }

    @Test
    fun `a note added after deleting the newest is still first`() {
        insert("One", "Two")
        delete("Two")
        insert("Three")
        assertEquals(listOf("Three", "One"), texts())
    }

    @Test
    fun `notes and deletions survive closing and reopening`() {
        insert("One", "Two", "Three")
        delete("Two")
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("Three", "One"), texts())
    }

    @Test
    fun `pinned notes come first, the newest first in each group`() {
        insert("One", "Two", "Three", "Four")
        setPinned("Three", true)
        setPinned("One", true)
        assertEquals(listOf("Three", "One", "Four", "Two"), texts())
        insert("Five")
        assertEquals(listOf("Three", "One", "Five", "Four", "Two"), texts())
    }

    @Test
    fun `an unpinned note goes back to its place`() {
        insert("One", "Two", "Three")
        setPinned("Two", true)
        setPinned("Two", false)
        assertEquals(listOf("Three", "Two", "One"), texts())
    }

    @Test
    fun `a note stays pinned after closing and reopening`() {
        insert("One", "Two")
        setPinned("One", true)
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("One" to true, "Two" to false), notes().map { it.text to it.pinned })
    }

    private fun notes() = runBlocking { database.noteDao().observeAll().first() }

    private fun texts() = notes().map { it.text }

    private fun insert(vararg texts: String) = runBlocking {
        texts.forEach { database.noteDao().insert(Note(text = it)) }
    }

    private fun delete(text: String) = runBlocking {
        database.noteDao().deleteById(notes().single { it.text == text }.id)
    }

    private fun setPinned(text: String, pinned: Boolean) = runBlocking {
        database.noteDao().setPinned(notes().single { it.text == text }.id, pinned)
    }
}
