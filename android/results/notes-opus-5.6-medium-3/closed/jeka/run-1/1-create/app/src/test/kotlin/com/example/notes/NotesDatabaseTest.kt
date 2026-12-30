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

/** Runs the real Room database, on the JVM. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)
    private val dao get() = database.noteDao()

    @After
    fun tearDown() = database.close()

    private suspend fun texts() = dao.observeNewestFirst().first().map { it.text }

    @Test
    fun `is empty at first start`() = runBlocking {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `returns the newest first`() = runBlocking {
        listOf("b", "c", "a").forEach { dao.insert(Note(text = it)) }
        assertEquals(listOf("a", "c", "b"), texts())
    }

    @Test
    fun `deletes only the given note`() = runBlocking {
        repeat(2) { dao.insert(Note(text = "same")) }
        val (newest, oldest) = dao.observeNewestFirst().first()
        dao.delete(newest.id)
        assertEquals(listOf(oldest), dao.observeNewestFirst().first())
    }

    @Test
    fun `keeps the notes when closed and opened again`() = runBlocking {
        dao.insert(Note(text = "Buy milk"))
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("Buy milk"), texts())
    }
}
