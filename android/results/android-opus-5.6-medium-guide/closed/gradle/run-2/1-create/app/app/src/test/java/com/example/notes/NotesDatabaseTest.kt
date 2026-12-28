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

/** The real Room database, in a file, on the JVM. */
@RunWith(RobolectricTestRunner::class)
class NotesDatabaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)

    @After
    fun tearDown() = database.close()

    @Test
    fun `starts empty`() = runBlocking {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `lists the newest first and deletes by id`() = runBlocking {
        val dao = database.noteDao()
        listOf("same", "other", "same").forEach { dao.insert(Note(text = it)) }
        assertEquals(listOf("same", "other", "same"), texts())
        dao.delete(dao.observeNewestFirst().first().last().id)
        assertEquals(listOf("same", "other"), texts())
    }

    @Test
    fun `keeps the notes and their order when closed and opened again`() = runBlocking {
        database.noteDao().insert(Note(text = "one"))
        database.noteDao().insert(Note(text = "two"))
        reopen()
        assertEquals(listOf("two", "one"), texts())

        // A note added after the newest was deleted is still the newest.
        database.noteDao().delete(database.noteDao().observeNewestFirst().first().first().id)
        reopen()
        database.noteDao().insert(Note(text = "three"))
        assertEquals(listOf("three", "one"), texts())
    }

    private fun reopen() {
        database.close()
        database = NotesDatabase.open(context)
    }

    private suspend fun texts() = database.noteDao().observeNewestFirst().first().map { it.text }
}
