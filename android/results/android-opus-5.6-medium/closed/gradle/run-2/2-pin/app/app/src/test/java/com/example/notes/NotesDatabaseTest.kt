package com.example.notes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The real Room database, on the JVM through Robolectric. */
@RunWith(RobolectricTestRunner::class)
class NotesDatabaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)
    private val dao get() = database.noteDao()

    @After
    fun tearDown() = database.close()

    @Test
    fun `is empty at first`() = runBlocking {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `lists newest first and deletes by id`() = runBlocking {
        listOf("one", "two", "three").forEach { dao.insert(Note(text = it)) }
        assertEquals(listOf("three", "two", "one"), texts())

        dao.deleteById(dao.observeNewestFirst().first()[1].id)
        assertEquals(listOf("three", "one"), texts())
    }

    @Test
    fun `notes are still there after closing and reopening`() = runBlocking {
        dao.insert(Note(text = "Buy milk"))
        database.close()

        database = NotesDatabase.open(context)
        assertEquals(listOf("Buy milk"), texts())
    }

    private suspend fun texts() = dao.observeNewestFirst().first().map { it.text }
}
