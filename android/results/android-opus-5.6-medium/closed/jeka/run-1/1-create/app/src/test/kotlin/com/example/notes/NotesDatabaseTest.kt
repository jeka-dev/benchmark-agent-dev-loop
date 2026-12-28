package com.example.notes

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The real Room database, run on the JVM by Robolectric. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private var database = open()

    private fun open() = NotesDatabase.open(ApplicationProvider.getApplicationContext())

    private suspend fun notes() = database.noteDao().observeNewestFirst().first()

    @After
    fun close() = database.close()

    @Test
    fun `is empty at first`() = runBlocking {
        assertEquals(emptyList<Note>(), notes())
    }

    @Test
    fun `keeps the notes, the newest first, once closed and opened again`() = runBlocking {
        listOf("one", "two", "three").forEach { database.noteDao().insert(Note(text = it)) }
        database.close()
        database = open()
        assertEquals(listOf("three", "two", "one"), notes().map { it.text })
    }

    @Test
    fun `deletes a note, and keeps the order of the next ones`() = runBlocking {
        listOf("one", "two").forEach { database.noteDao().insert(Note(text = it)) }
        database.noteDao().deleteById(notes().first().id)
        database.noteDao().insert(Note(text = "three"))
        assertEquals(listOf("three", "one"), notes().map { it.text })
    }
}
