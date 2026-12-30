package com.example.notes

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The storage, with the real Room database in a file. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private var database = open()

    private fun open() = NotesDatabase.open(ApplicationProvider.getApplicationContext())

    @After
    fun tearDown() = database.close()

    private suspend fun notes() = database.noteDao().observeNewestFirst().first()

    private suspend fun insert(text: String) = database.noteDao().insert(Note(text = text))

    @Test
    fun `gives the newest first, also after the newest has been deleted`() = runBlocking {
        insert("one")
        insert("two")
        insert("three")
        database.noteDao().delete(notes().first())
        insert("four")
        assertEquals(listOf("four", "two", "one"), notes().map { it.text })
    }

    @Test
    fun `keeps the notes when closed and opened again`() = runBlocking {
        insert("one")
        insert("two")
        database.close()
        database = open()
        assertEquals(listOf("two", "one"), notes().map { it.text })
    }
}
