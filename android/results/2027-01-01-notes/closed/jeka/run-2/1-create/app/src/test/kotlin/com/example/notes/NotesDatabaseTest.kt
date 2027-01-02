package com.example.notes

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The real Room database, in a file, on the JVM. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    @Test
    fun `is empty at first`() = withDatabase {
        assertEquals(emptyList<String>(), it.texts())
    }

    @Test
    fun `lists the newest first`() = withDatabase {
        listOf("b", "c", "a").forEach { text -> it.insert(Note(text = text)) }
        assertEquals(listOf("a", "c", "b"), it.texts())
    }

    @Test
    fun `a note added after deleting the newest is still the first`() = withDatabase {
        it.insert(Note(text = "one"))
        it.insert(Note(text = "two"))
        it.delete(it.observeAll().first().first().id)
        it.insert(Note(text = "three"))
        assertEquals(listOf("three", "one"), it.texts())
    }

    @Test
    fun `keeps additions and deletions when opened again`() {
        withDatabase {
            it.insert(Note(text = "kept"))
            it.insert(Note(text = "deleted"))
            it.delete(it.observeAll().first().first().id)
        }
        withDatabase { assertEquals(listOf("kept"), it.texts()) }
    }

    private suspend fun NoteDao.texts() = observeAll().first().map { it.text }

    private fun withDatabase(block: suspend (NoteDao) -> Unit) {
        val database = NotesDatabase.open(ApplicationProvider.getApplicationContext())
        try {
            runBlocking { block(database.noteDao()) }
        } finally {
            database.close()
        }
    }
}
