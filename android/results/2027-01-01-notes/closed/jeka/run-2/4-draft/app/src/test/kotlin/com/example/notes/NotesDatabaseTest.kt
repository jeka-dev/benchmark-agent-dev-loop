package com.example.notes

import android.content.Context
import android.database.sqlite.SQLiteDatabase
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

    @Test
    fun `lists the pinned notes first, the newest first in each group`() = withDatabase {
        listOf("a", "b", "c", "d").forEach { text -> it.insert(Note(text = text)) }
        // The order of the pins does not matter
        it.pin("c")
        it.pin("a")
        assertEquals(listOf("c", "a", "d", "b"), it.texts())

        it.pin("c", false)
        assertEquals(listOf("a", "d", "c", "b"), it.texts())

        it.insert(Note(text = "e"))
        assertEquals(listOf("a", "e", "d", "c", "b"), it.texts())
    }

    @Test
    fun `a note stays pinned when opened again`() {
        withDatabase {
            it.insert(Note(text = "pinned"))
            it.insert(Note(text = "other"))
            it.pin("pinned")
        }
        withDatabase {
            assertEquals(listOf("pinned" to true, "other" to false), it.observeAll().first().map { n -> n.text to n.pinned })
        }
    }

    @Test
    fun `keeps the notes of version 1, not pinned`() {
        createVersion1("old", "recent")
        withDatabase {
            assertEquals(
                listOf(Note(2, "recent", pinned = false), Note(1, "old", pinned = false)),
                it.observeAll().first(),
            )
            it.insert(Note(text = "new"))
            it.pin("old")
            assertEquals(listOf("old", "new", "recent"), it.texts())
        }
    }

    /** The database as version 1 of the application created it. */
    private fun createVersion1(vararg texts: String) {
        val file = ApplicationProvider.getApplicationContext<Context>().getDatabasePath("notes.db")
        file.parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE `notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)")
            texts.forEach { db.execSQL("INSERT INTO notes (text) VALUES (?)", arrayOf(it)) }
            db.version = 1
        }
    }

    private suspend fun NoteDao.pin(text: String, pinned: Boolean = true) =
        setPinned(observeAll().first().single { it.text == text }.id, pinned)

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
