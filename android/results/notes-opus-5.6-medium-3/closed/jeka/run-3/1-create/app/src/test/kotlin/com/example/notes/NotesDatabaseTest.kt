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

/** The real Room database, in a file, on the JVM. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)

    @After
    fun tearDown() = database.close()

    private suspend fun notes() = database.noteDao().observeNewestFirst().first()

    @Test
    fun `is empty at first start`() = runBlocking {
        assertEquals(emptyList<Note>(), notes())
    }

    @Test
    fun `lists the newest first`() = runBlocking {
        listOf("b", "c", "a").forEach { database.noteDao().insert(Note(text = it)) }
        assertEquals(listOf("a", "c", "b"), notes().map { it.text })
    }

    @Test
    fun `deletes a note`() = runBlocking {
        listOf("one", "two").forEach { database.noteDao().insert(Note(text = it)) }
        database.noteDao().delete(notes().first { it.text == "one" }.id)
        assertEquals(listOf("two"), notes().map { it.text })
    }

    @Test
    fun `keeps the notes when closed and opened again`() = runBlocking {
        database.noteDao().insert(Note(text = "Buy milk"))
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("Buy milk"), notes().map { it.text })
    }
}
