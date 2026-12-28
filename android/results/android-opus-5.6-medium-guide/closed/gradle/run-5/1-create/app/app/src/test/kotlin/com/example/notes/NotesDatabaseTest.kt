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

/** The real Room database, on the JVM with Robolectric. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)

    @After
    fun tearDown() = database.close()

    private suspend fun texts() = database.noteDao().observeNewestFirst().first().map { it.text }

    private suspend fun insert(vararg texts: String) =
        texts.forEach { database.noteDao().insert(Note(text = it)) }

    @Test
    fun startsEmpty() = runBlocking {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun listsTheNewestFirst() = runBlocking {
        insert("b", "c", "a")
        assertEquals(listOf("a", "c", "b"), texts())
    }

    @Test
    fun aNoteAddedAfterDeletingTheNewestIsStillFirst() = runBlocking {
        insert("one", "two")
        val newest = database.noteDao().observeNewestFirst().first().first()
        database.noteDao().delete(newest.id)
        insert("three")
        assertEquals(listOf("three", "one"), texts())
    }

    @Test
    fun keepsTheNotesWhenReopened() = runBlocking {
        insert("one", "two")
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("two", "one"), texts())
    }
}
