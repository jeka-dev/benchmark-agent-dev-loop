package com.example.notes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.notes.data.NotesDatabase
import com.example.notes.data.NotesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The real Room database, on the JVM thanks to Robolectric. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)
    private val repository get() = NotesRepository(database.noteDao())

    @After
    fun close() = database.close()

    private fun reopen() {
        database.close()
        database = NotesDatabase.open(context)
    }

    private suspend fun texts() = repository.notes.first().map { it.text }

    @Test
    fun `a new database is empty`() = runTest {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `notes are listed newest first`() = runTest {
        listOf("b", "c", "a").forEach { repository.add(it) }
        assertEquals(listOf("a", "c", "b"), texts())
    }

    @Test
    fun `notes and deletions survive reopening the database`() = runTest {
        listOf("One", "Two", "Three").forEach { repository.add(it) }
        repository.delete(repository.notes.first().single { it.text == "Two" })
        reopen()
        assertEquals(listOf("Three", "One"), texts())
    }

    @Test
    fun `a note added after deleting the newest and reopening is still first`() = runTest {
        repository.add("Old")
        repository.add("Deleted")
        repository.delete(repository.notes.first().first())
        reopen()
        repository.add("New")
        assertEquals(listOf("New", "Old"), texts())
    }
}
