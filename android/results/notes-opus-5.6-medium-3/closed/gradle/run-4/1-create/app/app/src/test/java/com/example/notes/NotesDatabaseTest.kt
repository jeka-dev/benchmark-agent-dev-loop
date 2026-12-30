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
    fun `the database is empty at first`() = runBlocking {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `the newest note comes first, also after a deletion`() = runBlocking {
        add("one", "two")
        dao().deleteById(dao().observeNewestFirst().first().first().id)
        add("three")
        assertEquals(listOf("three", "one"), texts())
    }

    @Test
    fun `the notes are still there when the database is opened again`() = runBlocking {
        add("one", "two")
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("two", "one"), texts())
    }

    private fun dao() = database.noteDao()

    private suspend fun add(vararg texts: String) = texts.forEach { dao().insert(Note(text = it)) }

    private suspend fun texts() = dao().observeNewestFirst().first().map { it.text }
}
