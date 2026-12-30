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

/** The real Room database, on a file, with Robolectric. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private var database = open()

    @After
    fun tearDown() = database.close()

    @Test
    fun `is empty when created`() = assertEquals(emptyList<String>(), texts())

    @Test
    fun `returns the newest first, also after deleting the newest`() {
        insert("a", "b", "c")
        assertEquals(listOf("c", "b", "a"), texts())
        runBlocking { database.noteDao().deleteById(notes().first().id) }
        insert("d")
        assertEquals(listOf("d", "b", "a"), texts())
    }

    @Test
    fun `keeps the notes and the deletions when closed and opened again`() {
        insert("a", "b", "c")
        runBlocking { database.noteDao().deleteById(notes()[1].id) }
        database.close()
        database = open()
        assertEquals(listOf("c", "a"), texts())
    }

    private fun open() = NotesDatabase.open(ApplicationProvider.getApplicationContext<Context>())

    private fun insert(vararg texts: String) = runBlocking {
        texts.forEach { database.noteDao().insert(Note(text = it)) }
    }

    private fun notes() = runBlocking { database.noteDao().observeNewestFirst().first() }

    private fun texts() = notes().map { it.text }
}
