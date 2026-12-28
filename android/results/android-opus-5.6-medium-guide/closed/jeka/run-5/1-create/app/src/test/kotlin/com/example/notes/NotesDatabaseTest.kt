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

@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)

    @After
    fun tearDown() = database.close()

    @Test
    fun `is empty at first`() = assertEquals(emptyList<String>(), texts())

    @Test
    fun `lists the newest first`() {
        insert("One", "Two", "Three")
        assertEquals(listOf("Three", "Two", "One"), texts())
    }

    @Test
    fun `deletes a note, and still puts the next one first`() {
        insert("One", "Two")
        runBlocking { database.noteDao().delete(notes().first().id) }
        assertEquals(listOf("One"), texts())
        insert("Three")
        assertEquals(listOf("Three", "One"), texts())
    }

    @Test
    fun `keeps the notes when it is closed and opened again`() {
        insert("One", "Two")
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("Two", "One"), texts())
    }

    private fun insert(vararg texts: String) = runBlocking {
        texts.forEach { database.noteDao().insert(Note(text = it)) }
    }

    private suspend fun notes() = database.noteDao().newestFirst().first()

    private fun texts() = runBlocking { notes().map { it.text } }
}
