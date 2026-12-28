package com.example.notes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.notes.data.Note
import com.example.notes.data.NotesDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The real Room database, in a file, on the JVM with Robolectric. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private var database = open()

    @After
    fun tearDown() = database.close()

    @Test
    fun isEmptyAtFirst() = assertEquals(emptyList<String>(), texts())

    @Test
    fun listsTheNewestFirst() {
        insert("One", "Two", "Three")
        assertEquals(listOf("Three", "Two", "One"), texts())
    }

    @Test
    fun aNoteAddedAfterDeletingTheNewestIsStillFirst() {
        insert("One", "Two")
        delete("Two")
        insert("Three")
        assertEquals(listOf("Three", "One"), texts())
    }

    @Test
    fun keepsTheNotesWhenReopened() {
        insert("One", "Two", "Three")
        delete("Two")

        database.close()
        database = open()

        assertEquals(listOf("Three", "One"), texts())
    }

    private fun open() = NotesDatabase.open(ApplicationProvider.getApplicationContext<Context>())

    private fun notes(): List<Note> = runBlocking { database.noteDao().observeNewestFirst().first() }

    private fun texts() = notes().map { it.text }

    private fun insert(vararg texts: String) = runBlocking {
        texts.forEach { database.noteDao().insert(Note(text = it)) }
    }

    private fun delete(text: String) = runBlocking {
        database.noteDao().deleteById(notes().single { it.text == text }.id)
    }
}
