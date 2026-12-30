package com.example.notes

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Runs the real Room database, in a file, on the JVM. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class NotesDatabaseTest {
    private var database = open()

    private fun open() = NotesDatabase.open(ApplicationProvider.getApplicationContext())

    private suspend fun notes() = database.noteDao().observeNewestFirst().first()

    private suspend fun insert(vararg texts: String) =
        texts.forEach { database.noteDao().insert(Note(text = it)) }

    @After
    fun tearDown() = database.close()

    @Test
    fun startsEmpty() = runBlocking {
        assertEquals(emptyList<Note>(), notes())
    }

    @Test
    fun listsTheNewestFirst() = runBlocking {
        insert("b", "c", "a")
        assertEquals(listOf("a", "c", "b"), notes().map { it.text })
    }

    @Test
    fun aNoteAddedAfterADeletionIsStillTheNewest() = runBlocking {
        insert("one", "two")
        val deleted = notes().first()
        database.noteDao().delete(deleted.id)
        insert("three")
        assertEquals(listOf("three", "one"), notes().map { it.text })
        assertTrue(notes().first().id > deleted.id)
    }

    @Test
    fun notesAndDeletionsSurviveReopening() = runBlocking {
        insert("one", "two", "three")
        database.noteDao().delete(notes()[1].id)
        database.close()
        database = open()
        assertEquals(listOf("three", "one"), notes().map { it.text })
    }
}
