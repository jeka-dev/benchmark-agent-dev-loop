package com.example.notes

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.notes.data.Note
import com.example.notes.data.NotesDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Runs the real Room database. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var database: NotesDatabase

    @Before
    fun setUp() {
        context.deleteDatabase("test.db")
        database = open()
    }

    @After
    fun tearDown() {
        database.close()
        context.deleteDatabase("test.db")
    }

    @Test
    fun theDatabaseIsEmptyAtFirst() = runTest {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun theNotesAreStillThereWhenTheDatabaseIsOpenedAgain() = runTest {
        database.noteDao().insert(Note(text = "one"))
        database.noteDao().insert(Note(text = "two"))

        database.close()
        database = open()

        assertEquals(listOf("one", "two"), texts().sorted())
    }

    @Test
    fun theIdOfADeletedNoteIsNotUsedAgain() = runTest {
        val dao = database.noteDao()
        dao.insert(Note(text = "one"))
        val deleted = dao.observeAll().first().single()

        dao.delete(deleted.id)
        dao.insert(Note(text = "two"))

        assertTrue(dao.observeAll().first().single().id > deleted.id)
    }

    private fun open() = NotesDatabase.open(context, "test.db")

    private suspend fun texts() = database.noteDao().observeAll().first().map { it.text }
}
