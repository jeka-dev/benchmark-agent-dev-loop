package com.example.notes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The real Room database, in a file, on the JVM with Robolectric. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)
    private val dao get() = database.noteDao()

    @After
    fun tearDown() = database.close()

    @Test
    fun `it is empty at first`() = runBlocking {
        assertTrue(dao.observeNewestFirst().first().isEmpty())
    }

    @Test
    fun `the notes are still there, in order, after reopening the database`() = runBlocking {
        for (text in listOf("one", "two", "three")) dao.insert(Note(text = text))
        reopen()
        assertEquals(listOf("three", "two", "one"), texts())
    }

    @Test
    fun `a deleted note does not come back`() = runBlocking {
        for (text in listOf("same", "other", "same")) dao.insert(Note(text = text))
        dao.delete(dao.observeNewestFirst().first().first().id)
        reopen()
        assertEquals(listOf("other", "same"), texts())
    }

    @Test
    fun `a note added after deleting the newest one is first`() = runBlocking {
        for (text in listOf("one", "two")) dao.insert(Note(text = text))
        val deleted = dao.observeNewestFirst().first().first()
        dao.delete(deleted.id)
        dao.insert(Note(text = "three"))
        val notes = dao.observeNewestFirst().first()
        assertEquals(listOf("three", "one"), notes.map { it.text })
        assertTrue(notes.first().id > deleted.id)
    }

    private fun reopen() {
        database.close()
        database = NotesDatabase.open(context)
    }

    private suspend fun texts() = dao.observeNewestFirst().first().map { it.text }
}
