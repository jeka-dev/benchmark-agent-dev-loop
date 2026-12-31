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

/** The actual Room database, in a file, on the JVM. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private fun <T> withDatabase(block: suspend (NoteRepository) -> T): T {
        val database = NotesDatabase.open(ApplicationProvider.getApplicationContext<Context>())
        try {
            return runBlocking { block(NoteRepository(database.noteDao(), SortSettings(FakePreferences()))) }
        } finally {
            database.close()
        }
    }

    private fun texts() = withDatabase { repository -> repository.notes.first().items.map { it.text } }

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
            repository.delete(repository.notes.first().items.first())
        }
        assertEquals(listOf("other", "same"), texts())
    }

    @Test
    fun noteAddedAfterDeletingTheNewestIsFirst() {
        withDatabase { repository ->
            repository.add("a")
            repository.add("b")
            repository.delete(repository.notes.first().items.first())
            repository.add("c")
        }
        assertEquals(listOf("c", "a"), texts())
    }

    @Test
    fun pinIsKeptWhenReopened() {
        withDatabase { repository ->
            listOf("a", "b", "c").forEach { repository.add(it) }
            repository.setPinned(repository.notes.first().items.last(), true)
        }
        assertEquals(listOf("a", "c", "b"), texts())
        withDatabase { repository -> repository.setPinned(repository.notes.first().items.first(), false) }
        assertEquals(listOf("c", "b", "a"), texts())
    }

    @Test
    fun pinnedNotesAreNewestFirst() {
        withDatabase { repository ->
            listOf("a", "b", "c", "d").forEach { repository.add(it) }
            val byText = repository.notes.first().items.associateBy { it.text }
            repository.setPinned(byText.getValue("c"), true)
            repository.setPinned(byText.getValue("a"), true)
        }
        assertEquals(listOf("c", "a", "d", "b"), texts())
    }

    /** The database as version 1.0.0 of the application created it. */
    @Test
    fun notesOfTheFirstVersionAreKept() {
        val file = ApplicationProvider.getApplicationContext<Context>().getDatabasePath(NotesDatabase.FILE_NAME)
        file.parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE IF NOT EXISTS `notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT INTO room_master_table (id,identity_hash) VALUES(42, '676de143168f787ba883a93e2777812b')")
            db.execSQL("INSERT INTO notes (text) VALUES ('old'), ('recent')")
            db.version = 1
        }

        val migrated = withDatabase { it.notes.first().items }
        assertEquals(listOf(Note(2, "recent", pinned = false), Note(1, "old", pinned = false)), migrated)

        withDatabase { repository ->
            repository.setPinned(migrated.last(), true)
            repository.add("new")
        }
        assertEquals(listOf("old", "new", "recent"), texts())
    }
}
