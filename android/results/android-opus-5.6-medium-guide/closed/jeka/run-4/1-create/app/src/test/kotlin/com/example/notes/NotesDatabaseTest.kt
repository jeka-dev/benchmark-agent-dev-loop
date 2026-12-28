package com.example.notes

import android.content.Context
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

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `keeps the notes, the newest first, when it is closed and opened again`() {
        withDao { dao ->
            assertEquals(emptyList<Note>(), dao.newestFirst().first())
            listOf("one", "two", "three").forEach { dao.insert(Note(text = it)) }
        }
        withDao { dao ->
            assertEquals(listOf("three", "two", "one"), dao.newestFirst().first().map { it.text })
        }
    }

    @Test
    fun `a deleted note does not come back, and its id is not reused`() {
        withDao { dao ->
            listOf("one", "two").forEach { dao.insert(Note(text = it)) }
            dao.delete(dao.newestFirst().first().first().id)
        }
        withDao { dao ->
            dao.insert(Note(text = "three"))
            assertEquals(listOf(Note(3, "three"), Note(1, "one")), dao.newestFirst().first())
        }
    }

    private fun withDao(block: suspend (NoteDao) -> Unit) {
        val database = NotesDatabase.open(context)
        try {
            runBlocking { block(database.noteDao()) }
        } finally {
            database.close()
        }
    }
}
