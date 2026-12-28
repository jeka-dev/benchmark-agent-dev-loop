package com.example.notes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The real Room database, in a file, on the JVM. */
@RunWith(RobolectricTestRunner::class)
class NotesDatabaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)

    @After
    fun tearDown() = database.close()

    @Test
    fun `is empty at first`() = runTest {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `lists the newest first`() = runTest {
        insert("B", "C", "A")

        assertEquals(listOf("A", "C", "B"), texts())
    }

    @Test
    fun `a note added after deleting the newest is still the first`() = runTest {
        insert("Old", "Deleted")
        database.noteDao().delete(notes().first().id)
        insert("New")

        assertEquals(listOf("New", "Old"), texts())
    }

    @Test
    fun `keeps the notes when it is closed and opened again`() = runTest {
        insert("First", "Deleted", "Last")
        database.noteDao().delete(notes()[1].id)

        database.close()
        database = NotesDatabase.open(context)

        assertEquals(listOf("Last", "First"), texts())
    }

    private suspend fun insert(vararg texts: String) =
        texts.forEach { database.noteDao().insert(Note(text = it)) }

    private suspend fun notes() = database.noteDao().observeNewestFirst().first()

    private suspend fun texts() = notes().map { it.text }
}
