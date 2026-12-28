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

/** Runs on the JVM, against a real SQLite database file, with Robolectric. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)

    @After
    fun tearDown() = database.close()

    private fun reopen() {
        database.close()
        database = NotesDatabase.open(context)
    }

    private suspend fun insert(vararg texts: String) =
        texts.forEach { database.noteDao().insert(Note(text = it)) }

    private suspend fun notes() = database.noteDao().observeNewestFirst().first()

    private suspend fun texts() = notes().map { it.text }

    @Test
    fun `is empty at first`() = runBlocking {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `lists the newest first`() = runBlocking {
        insert("b", "c", "a")
        assertEquals(listOf("a", "c", "b"), texts())
    }

    @Test
    fun `deletes one note`() = runBlocking {
        insert("Same", "Same", "Other")
        val before = notes()
        database.noteDao().deleteById(before[1].id)
        assertEquals(listOf(before[0], before[2]), notes())
    }

    @Test
    fun `keeps the notes and their order when reopened`() = runBlocking {
        insert("one", "two", "three")
        database.noteDao().deleteById(notes().first().id)
        reopen()
        assertEquals(listOf("two", "one"), texts())
        insert("four")
        assertEquals(listOf("four", "two", "one"), texts())
    }
}
