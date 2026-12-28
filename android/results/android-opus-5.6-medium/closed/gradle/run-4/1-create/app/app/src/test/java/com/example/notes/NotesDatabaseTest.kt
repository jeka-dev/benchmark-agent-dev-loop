package com.example.notes

import com.example.notes.data.Note
import com.example.notes.data.NotesDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class NotesDatabaseTest {

    private var database = open()

    private fun open() = NotesDatabase.open(RuntimeEnvironment.getApplication())

    private suspend fun notes() = database.noteDao().observeNewestFirst().first()

    private suspend fun add(vararg texts: String) =
        texts.forEach { database.noteDao().insert(Note(text = it)) }

    @After
    fun tearDown() = database.close()

    @Test
    fun `is empty at first`() = runBlocking {
        assertEquals(emptyList<Note>(), notes())
    }

    @Test
    fun `lists the newest first`() = runBlocking {
        add("b", "c", "a")
        assertEquals(listOf("a", "c", "b"), notes().map { it.text })
    }

    @Test
    fun `a note added after deleting the newest is still the newest`() = runBlocking {
        add("1", "2")
        database.noteDao().delete(notes().first().id)
        add("3")
        assertEquals(listOf("3", "1"), notes().map { it.text })
    }

    @Test
    fun `keeps the notes when closed and opened again`() = runBlocking {
        add("kept", "deleted", "also kept")
        database.noteDao().delete(notes()[1].id)
        val before = notes()

        database.close()
        database = open()

        assertEquals(listOf("also kept", "kept"), before.map { it.text })
        assertEquals(before, notes())
    }
}
