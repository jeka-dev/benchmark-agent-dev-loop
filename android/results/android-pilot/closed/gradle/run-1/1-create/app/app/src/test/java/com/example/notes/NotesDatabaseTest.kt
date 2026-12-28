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

/** Runs the real Room database, on a file. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)

    @After
    fun close() = database.close()

    private suspend fun notes() = database.noteDao().observeNewestFirst().first()
    private suspend fun texts() = notes().map { it.text }

    @Test
    fun `the notes are listed newest first`() = runBlocking {
        for (text in listOf("b", "c", "a")) database.noteDao().insert(Note(text = text))
        assertEquals(listOf("a", "c", "b"), texts())
    }

    @Test
    fun `a note is deleted by its id`() = runBlocking {
        for (text in listOf("one", "two", "three")) database.noteDao().insert(Note(text = text))
        database.noteDao().delete(notes().single { it.text == "two" }.id)
        assertEquals(listOf("three", "one"), texts())
    }

    @Test
    fun `the notes are kept when the database is closed and opened again`() = runBlocking {
        for (text in listOf("one", "two")) database.noteDao().insert(Note(text = text))
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("two", "one"), texts())
    }
}
