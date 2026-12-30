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

/** Runs the real Room database on the JVM, with Robolectric. */
@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {

    private var database = open()

    private fun open() = NotesDatabase.open(ApplicationProvider.getApplicationContext<Context>())

    private suspend fun texts() = database.noteDao().observeAll().first().map { it.text }

    @After
    fun tearDown() = database.close()

    @Test
    fun `notes are listed newest first`() = runBlocking {
        listOf("b", "c", "a").forEach { database.noteDao().insert(Note(text = it)) }
        assertEquals(listOf("a", "c", "b"), texts())
    }

    @Test
    fun `a note added after deleting the newest one comes first`() = runBlocking {
        val dao = database.noteDao()
        listOf("first", "second").forEach { dao.insert(Note(text = it)) }
        dao.delete(dao.observeAll().first().first().id)
        dao.insert(Note(text = "third"))
        assertEquals(listOf("third", "first"), texts())
    }

    @Test
    fun `notes and deletions survive reopening the database`() = runBlocking {
        val dao = database.noteDao()
        listOf("kept", "deleted").forEach { dao.insert(Note(text = it)) }
        dao.delete(dao.observeAll().first().first().id)

        database.close()
        database = open()

        assertEquals(listOf("kept"), texts())
    }

    @Test
    fun `pinned notes come first, newest first in each group`() = runBlocking {
        val dao = database.noteDao()
        listOf("a", "b", "c", "d").forEach { dao.insert(Note(text = it)) }
        val ids = dao.observeAll().first().associate { it.text to it.id }

        // The order of pinning does not matter.
        dao.setPinned(ids.getValue("c"), true)
        dao.setPinned(ids.getValue("a"), true)
        assertEquals(listOf("c", "a", "d", "b"), texts())

        dao.insert(Note(text = "e"))
        assertEquals(listOf("c", "a", "e", "d", "b"), texts())

        dao.setPinned(ids.getValue("c"), false)
        assertEquals(listOf("a", "e", "d", "c", "b"), texts())
    }

    @Test
    fun `a note stays pinned after reopening the database`() = runBlocking {
        listOf("pinned", "other").forEach { database.noteDao().insert(Note(text = it)) }
        database.noteDao().setPinned(database.noteDao().observeAll().first().last().id, true)

        database.close()
        database = open()

        assertEquals(
            listOf("pinned" to true, "other" to false),
            database.noteDao().observeAll().first().map { it.text to it.pinned },
        )
    }

    @Test
    fun `the notes of version 1 are kept, and not pinned`() = runBlocking {
        database.close()
        createVersion1("first", "second")
        database = open()

        val dao = database.noteDao()
        assertEquals(
            listOf(Note(2, "second", pinned = false), Note(1, "first", pinned = false)),
            dao.observeAll().first(),
        )

        dao.setPinned(1, true)
        dao.insert(Note(text = "third"))
        assertEquals(listOf("first", "third", "second"), texts())
    }

    /** Creates the database file as version 1 of the application did, see `app/schemas`. */
    private fun createVersion1(vararg texts: String) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(NotesDatabase.FILE_NAME)
        context.openOrCreateDatabase(NotesDatabase.FILE_NAME, Context.MODE_PRIVATE, null).use { db ->
            db.execSQL("CREATE TABLE notes (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT INTO room_master_table VALUES(42, '676de143168f787ba883a93e2777812b')")
            texts.forEach { db.execSQL("INSERT INTO notes (text) VALUES (?)", arrayOf(it)) }
            db.version = 1
        }
    }
}
