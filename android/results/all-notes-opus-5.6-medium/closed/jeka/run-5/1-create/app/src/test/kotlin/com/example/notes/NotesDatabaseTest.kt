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

    private fun open() = NotesDatabase.open(ApplicationProvider.getApplicationContext())

    @After
    fun tearDown() = database.close()

    private suspend fun notes() = database.noteDao().observeNewestFirst().first()

    private suspend fun add(vararg texts: String) =
        texts.forEach { database.noteDao().insert(Note(text = it)) }

    @Test
    fun `is empty at first start`() = runBlocking {
        assertEquals(emptyList<Note>(), notes())
    }

    @Test
    fun `lists the newest first, also after deleting the newest`() = runBlocking {
        add("One", "Two", "Three")
        assertEquals(listOf("Three", "Two", "One"), notes().map { it.text })
        database.noteDao().deleteById(notes().first().id)
        add("Four")
        assertEquals(listOf("Four", "Two", "One"), notes().map { it.text })
    }

    @Test
    fun `keeps the notes when closed and opened again`() = runBlocking {
        add("One", "Two")
        database.close()
        database = open()
        assertEquals(listOf("Two", "One"), notes().map { it.text })
    }
}
