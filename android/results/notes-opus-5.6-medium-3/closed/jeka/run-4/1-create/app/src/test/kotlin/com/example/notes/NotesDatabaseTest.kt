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

/** The real Room database, on the JVM. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = NotesDatabase.open(context)

    @After
    fun tearDown() = database.close()

    @Test
    fun `is empty at first`() = assertEquals(emptyList<String>(), texts())

    @Test
    fun `returns the newest first, also after a deletion`() {
        insert("one", "two")
        delete("two")
        insert("three")
        assertEquals(listOf("three", "one"), texts())
    }

    @Test
    fun `keeps the notes when it is closed and opened again`() {
        insert("one", "two", "three")
        delete("two")
        database.close()
        database = NotesDatabase.open(context)
        assertEquals(listOf("three", "one"), texts())
    }

    private fun insert(vararg texts: String) = runBlocking {
        texts.forEach { database.noteDao().insert(Note(text = it)) }
    }

    private fun delete(text: String) = runBlocking {
        database.noteDao().deleteById(notes().single { it.text == text }.id)
    }

    private fun notes() = runBlocking { database.noteDao().observeNewestFirst().first() }

    private fun texts() = notes().map { it.text }
}
