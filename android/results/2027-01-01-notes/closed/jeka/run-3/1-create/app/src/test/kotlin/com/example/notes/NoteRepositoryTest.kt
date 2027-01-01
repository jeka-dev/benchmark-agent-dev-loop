package com.example.notes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NoteRepositoryTest {

    private lateinit var database: NoteDatabase
    private lateinit var repository: NoteRepository

    @Before
    fun open() {
        database = NoteDatabase.open(ApplicationProvider.getApplicationContext<Context>())
        repository = NoteRepository(database.noteDao())
    }

    @After
    fun close() = database.close()

    private suspend fun texts() = repository.notes.first().map { it.text }

    @Test
    fun `is empty at first start`() = runBlocking {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `trims the text, and keeps its inner spaces`() = runBlocking {
        repository.add("  Buy  milk \n")
        assertEquals(listOf("Buy  milk"), texts())
    }

    @Test
    fun `ignores a blank text`() = runBlocking {
        repository.add("")
        repository.add("  \n\t")
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `lists the newest first, also after a deletion`() = runBlocking {
        repository.add("one")
        repository.add("two")
        repository.delete(repository.notes.first().first())
        repository.add("three")
        assertEquals(listOf("three", "one"), texts())
    }

    @Test
    fun `deletes only the given note among identical ones`() = runBlocking {
        repeat(2) { repository.add("same") }
        val (newest, oldest) = repository.notes.first()
        repository.delete(newest)
        assertEquals(listOf(oldest), repository.notes.first())
    }

    @Test
    fun `keeps the notes when the database is closed and opened again`() = runBlocking {
        repository.add("one")
        repository.add("two")
        close()
        open()
        assertEquals(listOf("two", "one"), texts())
    }
}
