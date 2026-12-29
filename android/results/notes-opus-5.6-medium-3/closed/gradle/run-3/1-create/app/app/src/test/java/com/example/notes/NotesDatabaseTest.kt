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

/** Runs the real Room database on the JVM, with Robolectric. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private var database = open()

    private fun open() = NotesDatabase.open(ApplicationProvider.getApplicationContext<Context>())

    private suspend fun texts() = database.noteDao().observeNewestFirst().first().map { it.text }

    @After
    fun tearDown() = database.close()

    @Test
    fun `notes are listed newest first`() = runBlocking {
        listOf("b", "c", "a").forEach { database.noteDao().insert(Note(text = it)) }
        assertEquals(listOf("a", "c", "b"), texts())
    }

    @Test
    fun `a note added after deleting the newest one comes first`() = runBlocking {
        val dao = database.noteDao()
        listOf("first", "second").forEach { dao.insert(Note(text = it)) }
        dao.delete(dao.observeNewestFirst().first().first().id)
        dao.insert(Note(text = "third"))
        assertEquals(listOf("third", "first"), texts())
    }

    @Test
    fun `notes and deletions survive reopening the database`() = runBlocking {
        val dao = database.noteDao()
        listOf("kept", "deleted").forEach { dao.insert(Note(text = it)) }
        dao.delete(dao.observeNewestFirst().first().first().id)

        database.close()
        database = open()

        assertEquals(listOf("kept"), texts())
    }
}
