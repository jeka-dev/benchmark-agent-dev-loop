package com.example.notes

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The real Room database, in a file, on the JVM with Robolectric. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    @Test
    fun `starts empty`() = withDatabase { assertEquals(emptyList<String>(), it.texts()) }

    @Test
    fun `lists the newest first, and deletes by id`() = withDatabase { dao ->
        listOf("same", "other", "same").forEach { dao.insert(Note(text = it)) }
        assertEquals(listOf("same", "other", "same"), dao.texts())

        dao.delete(dao.observeNewestFirst().first().first().id)
        assertEquals(listOf("other", "same"), dao.texts())
    }

    @Test
    fun `keeps the notes when closed and opened again`() {
        withDatabase { dao -> listOf("one", "two").forEach { dao.insert(Note(text = it)) } }
        withDatabase { dao -> assertEquals(listOf("two", "one"), dao.texts()) }
    }

    private suspend fun NoteDao.texts() = observeNewestFirst().first().map { it.text }

    private fun withDatabase(block: suspend (NoteDao) -> Unit) {
        val database = NotesDatabase.open(ApplicationProvider.getApplicationContext())
        try {
            runBlocking { block(database.noteDao()) }
        } finally {
            database.close()
        }
    }
}
