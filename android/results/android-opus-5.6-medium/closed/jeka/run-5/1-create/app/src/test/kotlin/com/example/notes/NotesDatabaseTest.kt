package com.example.notes

import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NotesDatabaseTest {

    private var database = open()
    private val dao get() = database.noteDao()

    @After
    fun close() = database.close()

    @Test
    fun `is empty at first`() = assertEquals(emptyList<String>(), texts())

    @Test
    fun `lists the newest note first`() {
        insert("one", "two", "three")
        assertEquals(listOf("three", "two", "one"), texts())
    }

    @Test
    fun `deletes only the given note`() {
        insert("same", "other", "same")
        runBlocking { dao.delete(dao.newestFirst().first().first()) }
        assertEquals(listOf("other", "same"), texts())
    }

    @Test
    fun `keeps the notes and their order when it is closed and opened again`() {
        insert("one", "two")
        database.close()
        database = open()
        insert("three")
        assertEquals(listOf("three", "two", "one"), texts())
    }

    private fun open() = NotesDatabase.open(ApplicationProvider.getApplicationContext())

    private fun insert(vararg texts: String) = runBlocking { texts.forEach { dao.insert(Note(text = it)) } }

    private fun texts() = runBlocking { dao.newestFirst().first().map { it.text } }
}
