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

    @Test
    fun `lists the newest first`() = runBlocking {
        insert("First", "Second", "Third")
        assertEquals(listOf("Third", "Second", "First"), texts())
    }

    @Test
    fun `a note added after a deletion is still the newest`() = runBlocking {
        insert("First", "Second")
        database.noteDao().delete(notes().first().id)
        insert("Third")
        assertEquals(listOf("Third", "First"), texts())
    }

    @Test
    fun `keeps the notes when closed and opened again`() = runBlocking {
        assertEquals(emptyList<String>(), texts())
        insert("Kept", "Deleted")
        database.noteDao().delete(notes().first().id)
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("Kept"), texts())
    }

    private suspend fun insert(vararg texts: String) = texts.forEach { database.noteDao().insert(Note(text = it)) }

    private suspend fun notes() = database.noteDao().observeAll().first()

    private suspend fun texts() = notes().map { it.text }
}
