package com.example.notes

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The real Room database, in a file. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private var database = open()

    @After
    fun tearDown() = database.close()

    @Test
    fun `is empty at first start`() {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `gives the newest first, also after a deletion`() {
        insert("one", "two", "three")
        assertEquals(listOf("three", "two", "one"), texts())

        runBlocking { database.noteDao().delete(notes().first()) }
        insert("four")
        assertEquals(listOf("four", "two", "one"), texts())
    }

    @Test
    fun `keeps the notes when it is closed and opened again`() {
        insert("one", "two")
        database.close()
        database = open()
        assertEquals(listOf("two", "one"), texts())
    }

    private fun open() = NotesDatabase.open(ApplicationProvider.getApplicationContext())

    private fun insert(vararg texts: String) = runBlocking {
        texts.forEach { database.noteDao().insert(Note(text = it)) }
    }

    private fun notes() = runBlocking { database.noteDao().observeNewestFirst().first() }

    private fun texts() = notes().map { it.text }
}
