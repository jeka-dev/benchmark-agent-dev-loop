package com.example.notes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The actual Room database, in a file, on the JVM. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private fun <T> withDatabase(block: suspend (NoteRepository) -> T): T {
        val database = NotesDatabase.open(ApplicationProvider.getApplicationContext<Context>())
        try {
            return runBlocking { block(NoteRepository(database.noteDao())) }
        } finally {
            database.close()
        }
    }

    private fun texts() = withDatabase { repository -> repository.notes.first().map { it.text } }

    @Test
    fun isEmptyAtFirst() {
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun notesAreKeptNewestFirstWhenReopened() {
        withDatabase { it.add("first") }
        withDatabase { it.add("second") }
        assertEquals(listOf("second", "first"), texts())
    }

    @Test
    fun deletionIsKeptWhenReopened() {
        withDatabase { repository ->
            listOf("same", "other", "same").forEach { repository.add(it) }
            repository.delete(repository.notes.first().first())
        }
        assertEquals(listOf("other", "same"), texts())
    }

    @Test
    fun noteAddedAfterDeletingTheNewestIsFirst() {
        withDatabase { repository ->
            repository.add("a")
            repository.add("b")
            repository.delete(repository.notes.first().first())
            repository.add("c")
        }
        assertEquals(listOf("c", "a"), texts())
    }
}
