package com.example.notes

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The storage, with the real Room database, in a file. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private var database = open()

    @After
    fun close() = database.close()

    @Test
    fun `is empty at first start`() {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `gives the newest first`() {
        insert("One", "Two", "Three")
        assertEquals(listOf("Three", "Two", "One"), texts())
    }

    @Test
    fun `gives the newest first after the deletion of the newest`() {
        insert("One", "Two")
        delete("Two")
        insert("Three")
        assertEquals(listOf("Three", "One"), texts())
    }

    @Test
    fun `keeps the notes and the deletions when closed and opened again`() {
        insert("One", "Two", "Three")
        delete("Two")
        database.close()
        database = open()
        assertEquals(listOf("Three", "One"), texts())
    }

    private fun open() = NotesDatabase.open(ApplicationProvider.getApplicationContext())

    private fun notes() = runBlocking { database.noteDao().observeNewestFirst().first() }

    private fun texts() = notes().map { it.text }

    private fun insert(vararg texts: String) = runBlocking {
        texts.forEach { database.noteDao().insert(Note(text = it)) }
    }

    private fun delete(text: String) = runBlocking {
        database.noteDao().delete(notes().single { it.text == text }.id)
    }
}
