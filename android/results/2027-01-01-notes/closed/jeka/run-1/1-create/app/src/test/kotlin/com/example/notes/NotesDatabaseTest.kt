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

/** Room itself, with a real SQLite database in a file. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)

    private suspend fun texts() = database.noteDao().newestFirst().first().map { it.text }

    @After
    fun close() = database.close()

    @Test
    fun newestFirst() = runBlocking {
        listOf("b", "c", "a").forEach { database.noteDao().insert(Note(text = it)) }
        assertEquals(listOf("a", "c", "b"), texts())
    }

    @Test
    fun aNoteAddedAfterADeletionIsStillTheNewest() = runBlocking {
        val dao = database.noteDao()
        listOf("1", "2").forEach { dao.insert(Note(text = it)) }
        dao.delete(dao.newestFirst().first().first().id)
        dao.insert(Note(text = "3"))
        assertEquals(listOf("3", "1"), texts())
    }

    @Test
    fun notesAreStillThereWhenTheDatabaseIsReopened() = runBlocking {
        database.noteDao().insert(Note(text = "Buy milk"))
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("Buy milk"), texts())
    }
}
